package com.zenflow.app.ui.lock

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zenflow.app.data.local.preferences.SecuritySettings
import com.zenflow.app.data.local.preferences.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LockUiState(
    val isInitialized: Boolean = false,
    val isUnlocked: Boolean = false,
    val hasPin: Boolean = false,
    val biometricEnabled: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class LockViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LockUiState())
    val uiState: StateFlow<LockUiState> = _uiState.asStateFlow()

    val securitySettings: StateFlow<SecuritySettings> = preferencesRepository.securitySettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SecuritySettings())

    init {
        viewModelScope.launch {
            val settings = preferencesRepository.securitySettings.first()
            _uiState.value = LockUiState(
                isInitialized = true,
                isUnlocked = !settings.hasPin,
                hasPin = settings.hasPin,
                biometricEnabled = settings.biometricEnabled
            )
        }
    }

    fun submitPin(pin: String) {
        if (pin.length < 4) {
            _uiState.value = _uiState.value.copy(errorMessage = "Enter at least 4 digits.")
            return
        }
        viewModelScope.launch {
            val valid = preferencesRepository.verifyPin(pin)
            if (valid) {
                _uiState.value = _uiState.value.copy(isUnlocked = true, errorMessage = null)
            } else {
                _uiState.value = _uiState.value.copy(errorMessage = "Incorrect PIN. Please try again.")
            }
        }
    }

    fun onBiometricSuccess() {
        _uiState.value = _uiState.value.copy(isUnlocked = true, errorMessage = null)
    }

    fun onBiometricError(message: String) {
        _uiState.value = _uiState.value.copy(errorMessage = message)
    }

    fun lockNow() {
        viewModelScope.launch {
            val settings = preferencesRepository.securitySettings.first()
            if (settings.hasPin) {
                _uiState.value = _uiState.value.copy(
                    isUnlocked = false,
                    hasPin = true,
                    biometricEnabled = settings.biometricEnabled,
                    errorMessage = null
                )
            }
        }
    }
}
