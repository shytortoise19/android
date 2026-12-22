package com.zenflow.app.data.local

import android.content.Context
import android.util.Log
import java.io.File

internal object DatabaseFiles {
    /**
     * Moves the encrypted database and its WAL files aside. Returns false when there was nothing to move.
     * Throws if a file exists but cannot be renamed, so the caller does not replace it.
     */
    fun quarantine(context: Context, dbName: String): Boolean {
        val dbFile = context.getDatabasePath(dbName)
        val files = listOf(
            dbFile,
            File("${dbFile.path}-wal"),
            File("${dbFile.path}-shm")
        ).filter { it.exists() }
        if (files.isEmpty()) return false

        val stamp = System.nanoTime()
        files.forEach { file ->
            val dest = File(file.parentFile, "${file.name}.unreadable-$stamp")
            if (!file.renameTo(dest)) {
                throw DatabaseRecoveryException(
                    "Could not move ${file.name} aside before creating a new database."
                )
            }
        }
        Log.i(TAG, "Preserved unreadable database files with suffix .unreadable-$stamp")
        return true
    }

    private const val TAG = "ZenFlowDb"
}
