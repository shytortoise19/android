package com.zenflow.app.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.zenflow.app.core.network.DailyAffirmation
import com.zenflow.app.core.network.WordOfTheDay
import com.zenflow.app.core.security.KeystoreManager
import com.zenflow.app.core.security.PinCrypto
import com.zenflow.app.data.local.DATABASE_RECOVERY_NOTICE
import com.zenflow.app.data.local.DatabaseFiles
import com.zenflow.app.data.local.DatabaseRecoveryException
import com.zenflow.app.data.local.ZENFLOW_DATABASE_NAME
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "zenflow_prefs")

data class SecuritySettings(
    val hasPin: Boolean = false,
    val biometricEnabled: Boolean = false,
    val remindersEnabled: Boolean = true
)

@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val keystoreManager: KeystoreManager
) {
    private val json = Json { ignoreUnknownKeys = true }

    val securitySettings: Flow<SecuritySettings> = context.dataStore.data.map { prefs ->
        SecuritySettings(
            hasPin = !prefs[KEY_PIN_HASH].isNullOrBlank(),
            biometricEnabled = prefs[KEY_BIOMETRIC_ENABLED] ?: false,
            remindersEnabled = prefs[KEY_REMINDERS_ENABLED] ?: true
        )
    }

    val userName: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_USER_NAME].orEmpty()
    }

    val wakeUpMinutesOfDay: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[KEY_WAKEUP_MINUTES] ?: (7 * 60) // Default 07:00
    }

    val bedtimeMinutesOfDay: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[KEY_BEDTIME_MINUTES] ?: (22 * 60 + 30) // Default 22:30
    }

    val starredAffirmations: Flow<List<DailyAffirmation>> = context.dataStore.data.map { prefs ->
        val raw = prefs[KEY_STARRED_AFFIRMATIONS] ?: return@map emptyList()
        runCatching { json.decodeFromString<List<DailyAffirmation>>(raw) }.getOrDefault(emptyList())
    }

    val pomodoroWorkMinutes: Flow<Int> = context.dataStore.data.map { prefs ->
        (prefs[KEY_POMODORO_WORK] ?: 25).coerceIn(1, 180)
    }

    val pomodoroBreakMinutes: Flow<Int> = context.dataStore.data.map { prefs ->
        (prefs[KEY_POMODORO_BREAK] ?: 5).coerceIn(1, 60)
    }

    val databaseRecoveryNotice: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[KEY_DB_RECOVERY_NOTICE]?.takeIf { it.isNotBlank() }
    }

    /**
     * Returns the unwrapped SQLCipher passphrase. Runs on the IO dispatcher and never blocks
     * the caller with runBlocking. If the Keystore key is missing or the wrapped passphrase
     * cannot be opened, the existing database file is moved aside and a new passphrase is created.
     */
    suspend fun getOrCreateDatabasePassphrase(): ByteArray = withContext(Dispatchers.IO) {
        val wrapped = context.dataStore.data.first()[KEY_DB_PASSPHRASE]
        if (wrapped.isNullOrBlank()) {
            return@withContext createAndStorePassphrase()
        }
        try {
            keystoreManager.decryptPassphrase(wrapped)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            recoverFromUnusableKey(error)
        }
    }

    suspend fun setDatabaseRecoveryNotice(message: String) {
        context.dataStore.edit { it[KEY_DB_RECOVERY_NOTICE] = message }
    }

    suspend fun clearDatabaseRecoveryNotice() {
        context.dataStore.edit { it.remove(KEY_DB_RECOVERY_NOTICE) }
    }

    private suspend fun recoverFromUnusableKey(cause: Exception): ByteArray {
        val quarantined = try {
            DatabaseFiles.quarantine(context, ZENFLOW_DATABASE_NAME)
        } catch (move: Exception) {
            cause.addSuppressed(move)
            throw DatabaseRecoveryException(
                "The database key is unavailable, and the existing database could not be moved aside safely.",
                cause
            )
        }
        keystoreManager.discardMasterKey()
        context.dataStore.edit { it.remove(KEY_DB_PASSPHRASE) }
        if (quarantined) {
            setDatabaseRecoveryNotice(DATABASE_RECOVERY_NOTICE)
        }
        return createAndStorePassphrase()
    }

    private suspend fun createAndStorePassphrase(): ByteArray {
        val raw = keystoreManager.generateRandomPassphraseBytes()
        val encrypted = keystoreManager.encryptPassphrase(raw)
        context.dataStore.edit { it[KEY_DB_PASSPHRASE] = encrypted }
        return raw
    }

    suspend fun setPin(pin: String) {
        val hashed = PinCrypto.hashPin(pin)
        context.dataStore.edit { it[KEY_PIN_HASH] = hashed }
    }

    suspend fun verifyPin(pin: String): Boolean {
        val stored = context.dataStore.data.first()[KEY_PIN_HASH] ?: return false
        return PinCrypto.verifyPin(pin, stored)
    }

    suspend fun clearPin() {
        context.dataStore.edit {
            it.remove(KEY_PIN_HASH)
            it[KEY_BIOMETRIC_ENABLED] = false
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setRemindersEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_REMINDERS_ENABLED] = enabled }
    }

    suspend fun savePomodoroDurations(workMinutes: Int, breakMinutes: Int) {
        context.dataStore.edit {
            it[KEY_POMODORO_WORK] = workMinutes.coerceIn(1, 180)
            it[KEY_POMODORO_BREAK] = breakMinutes.coerceIn(1, 60)
        }
    }

    suspend fun getCachedWordOfTheDay(dateIso: String): WordOfTheDay? {
        val prefs = context.dataStore.data.first()
        if (prefs[KEY_WOTD_DATE] != dateIso) return null
        val raw = prefs[KEY_WOTD_JSON] ?: return null
        return runCatching { json.decodeFromString<WordOfTheDay>(raw) }.getOrNull()
    }

    suspend fun cacheWordOfTheDay(dateIso: String, word: WordOfTheDay) {
        context.dataStore.edit {
            it[KEY_WOTD_DATE] = dateIso
            it[KEY_WOTD_JSON] = json.encodeToString(word)
        }
    }

    suspend fun getCachedAffirmation(dateIso: String): DailyAffirmation? {
        val prefs = context.dataStore.data.first()
        if (prefs[KEY_AFFIRMATION_DATE] != dateIso) return null
        val raw = prefs[KEY_AFFIRMATION_JSON] ?: return null
        return runCatching { json.decodeFromString<DailyAffirmation>(raw) }.getOrNull()
    }

    suspend fun cacheAffirmation(dateIso: String, affirmation: DailyAffirmation) {
        context.dataStore.edit {
            it[KEY_AFFIRMATION_DATE] = dateIso
            it[KEY_AFFIRMATION_JSON] = json.encodeToString(affirmation)
        }
    }

    suspend fun setUserName(name: String) {
        context.dataStore.edit { it[KEY_USER_NAME] = name.trim().take(40) }
    }

    suspend fun setWakeUpTime(hour: Int, minute: Int) {
        val total = (hour.coerceIn(0, 23) * 60) + minute.coerceIn(0, 59)
        context.dataStore.edit { it[KEY_WAKEUP_MINUTES] = total }
    }

    suspend fun setBedtime(hour: Int, minute: Int) {
        val total = (hour.coerceIn(0, 23) * 60) + minute.coerceIn(0, 59)
        context.dataStore.edit { it[KEY_BEDTIME_MINUTES] = total }
    }

    suspend fun toggleStarAffirmation(affirmation: DailyAffirmation) {
        context.dataStore.edit { prefs ->
            val current = prefs[KEY_STARRED_AFFIRMATIONS]?.let {
                runCatching { json.decodeFromString<List<DailyAffirmation>>(it) }.getOrNull()
            }.orEmpty()
            val exists = current.any { it.text == affirmation.text }
            val updated = if (exists) {
                current.filterNot { it.text == affirmation.text }
            } else {
                listOf(affirmation) + current
            }
            prefs[KEY_STARRED_AFFIRMATIONS] = json.encodeToString(updated)
        }
    }

    companion object {
        private val KEY_USER_NAME = stringPreferencesKey("user_name")
        private val KEY_WAKEUP_MINUTES = intPreferencesKey("wakeup_minutes")
        private val KEY_BEDTIME_MINUTES = intPreferencesKey("bedtime_minutes")
        private val KEY_STARRED_AFFIRMATIONS = stringPreferencesKey("starred_affirmations")
        private val KEY_DB_PASSPHRASE = stringPreferencesKey("encrypted_db_passphrase")
        private val KEY_DB_RECOVERY_NOTICE = stringPreferencesKey("db_recovery_notice")
        private val KEY_PIN_HASH = stringPreferencesKey("pin_hash")
        private val KEY_BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        private val KEY_REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
        private val KEY_POMODORO_WORK = intPreferencesKey("pomodoro_work_minutes")
        private val KEY_POMODORO_BREAK = intPreferencesKey("pomodoro_break_minutes")
        private val KEY_WOTD_DATE = stringPreferencesKey("wotd_date")
        private val KEY_WOTD_JSON = stringPreferencesKey("wotd_json")
        private val KEY_AFFIRMATION_DATE = stringPreferencesKey("affirmation_date")
        private val KEY_AFFIRMATION_JSON = stringPreferencesKey("affirmation_json")
    }
}
