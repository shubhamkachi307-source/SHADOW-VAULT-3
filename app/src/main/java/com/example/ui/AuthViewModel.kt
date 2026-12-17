package com.example.ui

import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.VaultRepository
import com.example.security.AuthManager
import com.example.security.BiometricCapabilities
import com.example.security.PinVerifyResult
import com.example.security.SecuritySettings
import com.example.security.VaultSessionManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val pendingPin: String = "",
    val generatedRecoveryKey: String = "",
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
    val errorPulse: Int = 0,
    val lockoutRemainingSeconds: Long = 0L,
    val biometricCapabilities: BiometricCapabilities? = null
)

class AuthViewModel(
    private val authManager: AuthManager,
    private val sessionManager: VaultSessionManager,
    private val vaultRepository: VaultRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AuthUiState(biometricCapabilities = authManager.getBiometricCapabilities())
    )
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    val securitySettings: StateFlow<SecuritySettings> = authManager.securitySettingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = SecuritySettings()
        )

    private var lockoutTickerJob: Job? = null

    init {
        viewModelScope.launch {
            val settings = authManager.getSecuritySettings()
            val now = System.currentTimeMillis()
            if (settings.lockoutUntilEpochMs > now) {
                startLockoutCountdown((settings.lockoutUntilEpochMs - now) / 1000L)
            }
        }
    }

    fun refreshBiometricCapabilities() {
        _uiState.update { it.copy(biometricCapabilities = authManager.getBiometricCapabilities()) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun setPendingPin(pin: String) {
        _uiState.update { it.copy(pendingPin = pin, errorMessage = null) }
    }

    fun verifyConfirmPin(confirmPin: String): Boolean {
        val matches = confirmPin == _uiState.value.pendingPin && confirmPin.length == 6
        return if (matches) {
            val recoveryKey = authManager.generateRecoveryKey()
            _uiState.update {
                it.copy(
                    generatedRecoveryKey = recoveryKey,
                    errorMessage = null
                )
            }
            true
        } else {
            _uiState.update {
                it.copy(
                    errorMessage = "PINs do not match. Please try again.",
                    errorPulse = it.errorPulse + 1
                )
            }
            false
        }
    }

    fun savePinAndRecovery(
        securityQuestion: String?,
        securityAnswer: String?,
        onSaved: () -> Unit
    ) {
        val pin = _uiState.value.pendingPin
        val recoveryKey = _uiState.value.generatedRecoveryKey
        if (pin.length != 6 || recoveryKey.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Incomplete setup state. Please re-enter PIN.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            runCatching {
                authManager.configurePinAndRecovery(
                    pin = pin,
                    recoveryKey = recoveryKey,
                    securityQuestion = securityQuestion,
                    securityAnswer = securityAnswer
                )
            }.onSuccess {
                _uiState.update { it.copy(isBusy = false, pendingPin = "") }
                onSaved()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isBusy = false, errorMessage = err.message ?: "Failed to secure PIN")
                }
            }
        }
    }

    fun testAndEnableBiometric(
        activity: FragmentActivity,
        onCompleted: () -> Unit
    ) {
        val caps = authManager.getBiometricCapabilities()
        _uiState.update { it.copy(biometricCapabilities = caps, errorMessage = null) }
        if (!caps.isAvailable || !caps.isEnrolled) {
            _uiState.update { it.copy(errorMessage = caps.statusMessage) }
            return
        }

        authManager.authenticateWithBiometric(
            activity = activity,
            title = "Enable Shadow Vault Biometrics",
            subtitle = "Confirm your biometric credential to unlock the vault",
            negativeButtonText = "Cancel",
            onSuccess = {
                viewModelScope.launch {
                    authManager.setBiometricEnabled(true)
                    onCompleted()
                }
            },
            onError = { msg ->
                _uiState.update { it.copy(errorMessage = msg) }
            },
            onFallbackToPin = {
                // User chose cancel during setup
            }
        )
    }

    fun skipBiometricSetup(onCompleted: () -> Unit) {
        viewModelScope.launch {
            authManager.setBiometricEnabled(false)
            onCompleted()
        }
    }

    fun finishOnboardingAndUnlock() {
        sessionManager.unlock()
    }

    fun verifyUnlockPin(pin: String) {
        if (pin.length != 6 || _uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            when (val result = authManager.verifyPin(pin)) {
                is PinVerifyResult.Success -> {
                    vaultRepository.logSecurityEvent("UNLOCK_SUCCESS", "Unlocked via 6-digit PIN", isAlert = false)
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = null,
                            lockoutRemainingSeconds = 0L
                        )
                    }
                    sessionManager.unlock()
                }
                is PinVerifyResult.Invalid -> {
                    vaultRepository.logSecurityEvent(
                        "PIN_FAILED",
                        "Incorrect 6-digit PIN entered (${result.remainingBeforeCooldown} left before cooldown)",
                        isAlert = true
                    )
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = "Incorrect PIN. ${result.remainingBeforeCooldown} attempt(s) before cooldown.",
                            errorPulse = it.errorPulse + 1
                        )
                    }
                }
                is PinVerifyResult.LockedOut -> {
                    vaultRepository.logSecurityEvent(
                        "LOCKOUT_TRIGGERED",
                        "Brute-force cooldown activated for ${result.remainingSeconds}s",
                        isAlert = true
                    )
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = "Too many attempts. Vault cooldown active.",
                            errorPulse = it.errorPulse + 1
                        )
                    }
                    startLockoutCountdown(result.remainingSeconds)
                }
            }
        }
    }

    fun launchBiometricUnlock(activity: FragmentActivity) {
        val caps = authManager.getBiometricCapabilities()
        if (!caps.isAvailable || !caps.isEnrolled) {
            _uiState.update { it.copy(errorMessage = caps.statusMessage) }
            return
        }
        authManager.authenticateWithBiometric(
            activity = activity,
            title = "Unlock Shadow Vault",
            subtitle = "Authenticate to decrypt your private media",
            negativeButtonText = "Use 6-Digit PIN",
            onSuccess = {
                viewModelScope.launch {
                    vaultRepository.logSecurityEvent("UNLOCK_SUCCESS", "Unlocked via Android BiometricPrompt", isAlert = false)
                }
                _uiState.update { it.copy(errorMessage = null, lockoutRemainingSeconds = 0L) }
                sessionManager.unlock()
            },
            onError = { msg ->
                _uiState.update { it.copy(errorMessage = msg) }
            },
            onFallbackToPin = {
                // Keep PIN keypad active
            }
        )
    }

    fun recoverPinWithBackup(
        useSecurityQuestion: Boolean,
        recoveryKeyOrAnswer: String,
        newPin: String,
        confirmPin: String,
        onSuccess: () -> Unit
    ) {
        if (newPin.length != 6 || !newPin.all { it.isDigit() }) {
            _uiState.update { it.copy(errorMessage = "New PIN must be 6 digits.") }
            return
        }
        if (newPin != confirmPin) {
            _uiState.update { it.copy(errorMessage = "New PINs do not match.") }
            return
        }
        if (recoveryKeyOrAnswer.isBlank()) {
            _uiState.update {
                it.copy(
                    errorMessage = if (useSecurityQuestion) {
                        "Enter your security question answer."
                    } else {
                        "Enter your 24-character recovery key."
                    }
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            val verified = if (useSecurityQuestion) {
                authManager.verifySecurityAnswer(recoveryKeyOrAnswer)
            } else {
                authManager.verifyRecoveryKey(recoveryKeyOrAnswer)
            }
            if (verified) {
                authManager.updatePin(newPin)
                vaultRepository.logSecurityEvent(
                    "PIN_RECOVERED",
                    if (useSecurityQuestion) "PIN reset via Security Question" else "PIN reset via 24-Char Recovery Key",
                    isAlert = false
                )
                _uiState.update { it.copy(isBusy = false, lockoutRemainingSeconds = 0L, errorMessage = null) }
                sessionManager.unlock()
                onSuccess()
            } else {
                vaultRepository.logSecurityEvent(
                    "PIN_FAILED",
                    "Failed offline PIN recovery verification",
                    isAlert = true
                )
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        errorMessage = if (useSecurityQuestion) {
                            "Security answer did not match."
                        } else {
                            "Invalid backup recovery key."
                        },
                        errorPulse = it.errorPulse + 1
                    )
                }
            }
        }
    }

    private fun startLockoutCountdown(seconds: Long) {
        lockoutTickerJob?.cancel()
        lockoutTickerJob = viewModelScope.launch {
            var remaining = seconds.coerceAtLeast(1L)
            while (remaining > 0L) {
                _uiState.update { it.copy(lockoutRemainingSeconds = remaining) }
                delay(1000L)
                remaining--
            }
            _uiState.update { it.copy(lockoutRemainingSeconds = 0L, errorMessage = null) }
        }
    }

    class Factory(
        private val authManager: AuthManager,
        private val sessionManager: VaultSessionManager,
        private val vaultRepository: VaultRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AuthViewModel(authManager, sessionManager, vaultRepository) as T
        }
    }
}
