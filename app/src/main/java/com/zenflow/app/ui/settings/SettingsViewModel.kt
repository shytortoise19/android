package com.zenflow.app.ui.settings

import android.content.Context
import android.net.Uri
import com.zenflow.app.core.security.BackupCipher
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zenflow.app.core.security.BiometricHelper
import com.zenflow.app.data.local.preferences.SecuritySettings
import com.zenflow.app.data.local.preferences.UserPreferencesRepository
import com.zenflow.app.data.repository.BackupRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class SettingsUiState(
    val userName: String = "",
    val wakeUpHour: Int = 7,
    val wakeUpMinute: Int = 0,
    val bedtimeHour: Int = 22,
    val bedtimeMinute: Int = 30,
    val security: SecuritySettings = SecuritySettings(),
    val biometricHardwareAvailable: Boolean = false,
    val statusMessage: String? = null
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesRepository: UserPreferencesRepository,
    private val keys: com.zenflow.app.core.security.KeystoreManager,
    private val timer: com.zenflow.app.ui.pomodoro.FocusEngine,
    private val backupRepository: BackupRepository
) : ViewModel() {

    private val statusFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesRepository.userName,
        preferencesRepository.wakeUpMinutesOfDay,
        preferencesRepository.bedtimeMinutesOfDay,
        preferencesRepository.securitySettings,
        statusFlow
    ) { userName, wakeUpMins, bedtimeMins, security, msg ->
        SettingsUiState(
            userName = userName,
            wakeUpHour = wakeUpMins / 60,
            wakeUpMinute = wakeUpMins % 60,
            bedtimeHour = bedtimeMins / 60,
            bedtimeMinute = bedtimeMins % 60,
            security = security,
            biometricHardwareAvailable = BiometricHelper.isBiometricAvailable(context),
            statusMessage = msg
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun clearStatus() { statusFlow.value = null }

    fun saveUserSettings(name: String, wakeHour: Int, wakeMin: Int, sleepHour: Int, sleepMin: Int) {
        viewModelScope.launch {
            preferencesRepository.setUserName(name)
            preferencesRepository.setWakeUpTime(wakeHour, wakeMin)
            preferencesRepository.setBedtime(sleepHour, sleepMin)
            statusFlow.value = "User settings saved."
        }
    }

    fun setPin(pin: String) {
        if (pin.length < 4 || !pin.all { it.isDigit() }) {
            statusFlow.value = "PIN must be at least 4 digits."
            return
        }
        viewModelScope.launch {
            preferencesRepository.setPin(pin)
            statusFlow.value = "PIN lock enabled."
        }
    }

    fun removePin() {
        viewModelScope.launch {
            preferencesRepository.clearPin()
            statusFlow.value = "PIN lock disabled."
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setBiometricEnabled(enabled)
            statusFlow.value = if (enabled) "Biometric unlock enabled." else "Biometric unlock disabled."
        }
    }

    fun setRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setRemindersEnabled(enabled)
            statusFlow.value = if (enabled) "Daily reminders enabled." else "Daily reminders paused."
        }
    }

    private val recovery = android.util.AtomicFile(java.io.File(context.noBackupFilesDir, "before-restore"))
    val preview = MutableStateFlow<String?>(null)
    val busy = MutableStateFlow(false)
    private var pending: String? = null

    private fun runBackup(block: suspend () -> Unit) {
        if (!busy.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { block() }
            } catch (e: com.zenflow.app.data.repository.HabitTimerInProgress) {
                statusFlow.value = "Finish or discard active habit timers before restoring."
            } catch (e: Exception) {
                statusFlow.value = "Backup failed. Check the file, password and available space."
            } finally {
                busy.value = false
            }
        }
    }

    fun export(uri: Uri, password: String) = runBackup {
        val json = backupRepository.exportJson()
        backupRepository.preview(json)
        val bytes = if (password.isEmpty()) json.toByteArray() else BackupCipher.seal(json, password)
        if (bytes.size > 32 * 1024 * 1024) {
            statusFlow.value = "Backup exceeds the 32 MB restore limit. No data was written."
            return@runBackup
        }
        requireNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(bytes) }
        statusFlow.value = "Backup saved."
    }

    fun inspect(uri: Uri?, password: String) = runBackup {
        val raw = if (uri == null) {
            keys.decryptPassphrase(recovery.readFully().decodeToString()).decodeToString()
        } else {
            val bytes = requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                val buffer = java.io.ByteArrayOutputStream()
                val chunk = ByteArray(8192)
                while (true) {
                    val n = input.read(chunk)
                    if (n < 0) break
                    require(buffer.size() + n <= 32 * 1024 * 1024)
                    buffer.write(chunk, 0, n)
                }
                buffer.toByteArray()
            }
            if (password.isEmpty()) bytes.decodeToString(throwOnInvalidSequence = true)
            else BackupCipher.open(bytes, password)
        }
        val summary = backupRepository.preview(raw)
        pending = raw
        preview.value = summary
    }

    fun discard() {
        pending = null
        preview.value = null
    }

    fun restore() {
        if (timer.active) {
            statusFlow.value = "Finish or stop your focus session before restoring."
            discard()
            return
        }
        val raw = pending ?: return
        discard()
        runBackup {
            backupRepository.importJson(raw) { json ->
                val data = keys.encryptPassphrase(json.toByteArray()).toByteArray()
                val file = recovery.startWrite()
                try {
                    file.write(data)
                    recovery.finishWrite(file)
                } catch (e: Exception) {
                    recovery.failWrite(file)
                    throw e
                }
            }
            statusFlow.value = "Backup restored."
        }
    }
}
