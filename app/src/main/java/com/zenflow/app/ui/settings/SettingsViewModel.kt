package com.zenflow.app.ui.settings

import android.content.Context
import android.net.Uri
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

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val jsonString = backupRepository.exportJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(jsonString.toByteArray(Charsets.UTF_8))
                    } ?: error("Cannot open output file")
                }
                statusFlow.value = "Backup exported successfully."
            } catch (e: Exception) {
                statusFlow.value = "Export failed: ${e.message}"
            }
        }
    }

    fun importBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val rawJson = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Cannot read selected file")
                }
                backupRepository.importJson(rawJson)
                statusFlow.value = "Backup imported successfully."
            } catch (e: Exception) {
                statusFlow.value = "Import failed: invalid backup file."
            }
        }
    }
}
