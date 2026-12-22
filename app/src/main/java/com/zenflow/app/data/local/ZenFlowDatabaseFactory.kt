package com.zenflow.app.data.local

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import com.zenflow.app.data.local.preferences.UserPreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Opens the encrypted database on a background dispatcher. Passphrase lookup is suspend,
 * so startup does not call runBlocking.
 */
@Singleton
class ZenFlowDatabaseFactory @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesRepository: UserPreferencesRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val opened = CompletableFuture<ZenFlowDatabase>()
    private val startLock = Any()
    @Volatile private var started = false

    fun warmUp() {
        startOpening()
    }

    fun get(): ZenFlowDatabase {
        startOpening()
        try {
            return opened.join()
        } catch (error: CompletionException) {
            throw error.cause ?: error
        }
    }

    private fun startOpening() {
        synchronized(startLock) {
            if (started) return
            started = true
            scope.launch {
                try {
                    opened.complete(openRecovering())
                } catch (error: Throwable) {
                    opened.completeExceptionally(error)
                }
            }
        }
    }

    private suspend fun openRecovering(): ZenFlowDatabase {
        System.loadLibrary("sqlcipher")
        val passphrase = preferencesRepository.getOrCreateDatabasePassphrase()
        try {
            return open(passphrase)
        } catch (error: Exception) {
            if (!isRecoverableOpenFailure(error)) throw error
            try {
                val quarantined = DatabaseFiles.quarantine(context, ZENFLOW_DATABASE_NAME)
                if (quarantined) {
                    preferencesRepository.setDatabaseRecoveryNotice(DATABASE_RECOVERY_NOTICE)
                }
            } catch (move: Exception) {
                error.addSuppressed(move)
                throw error
            }
            try {
                return open(passphrase)
            } catch (second: Exception) {
                throw DatabaseRecoveryException(
                    "ZenFlow could not create a new encrypted database.",
                    second
                )
            }
        }
    }

    private fun open(passphrase: ByteArray): ZenFlowDatabase {
        val database = Room.databaseBuilder(
            context,
            ZenFlowDatabase::class.java,
            ZENFLOW_DATABASE_NAME
        )
            .openHelperFactory(SupportOpenHelperFactory(passphrase.copyOf()))
            .addMigrations(*DatabaseMigrations.ALL)
            .build()
        try {
            val sqlite: SupportSQLiteDatabase = database.openHelper.writableDatabase
            sqlite.query("SELECT 1").close()
            return database
        } catch (error: Exception) {
            runCatching { database.close() }
            throw error
        }
    }
}
