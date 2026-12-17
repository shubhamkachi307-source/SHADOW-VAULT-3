package com.example.security

import android.os.SystemClock
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class VaultLockState {
    LOADING,
    NEEDS_ONBOARDING,
    LOCKED,
    UNLOCKED
}

class VaultSessionManager(
    private val authManager: AuthManager
) : DefaultLifecycleObserver {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _lockState = MutableStateFlow(VaultLockState.LOADING)
    val lockState: StateFlow<VaultLockState> = _lockState.asStateFlow()

    private var backgroundedElapsedMs: Long? = null

    /**
     * Set while an external system picker (Android Photo Picker or SAF) is open
     * so returning with selected media does not falsely trigger background auto-lock.
     */
    @Volatile
    var isSystemPickerActive: Boolean = false

    fun initialize() {
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
        refreshInitialState()
    }

    fun refreshInitialState() {
        scope.launch {
            val pinConfigured = authManager.isPinConfigured()
            _lockState.value = if (pinConfigured) {
                VaultLockState.LOCKED
            } else {
                VaultLockState.NEEDS_ONBOARDING
            }
        }
    }

    fun unlock() {
        backgroundedElapsedMs = null
        _lockState.value = VaultLockState.UNLOCKED
    }

    fun lockNow() {
        backgroundedElapsedMs = null
        scope.launch {
            val pinConfigured = authManager.isPinConfigured()
            _lockState.value = if (pinConfigured) {
                VaultLockState.LOCKED
            } else {
                VaultLockState.NEEDS_ONBOARDING
            }
        }
    }

    override fun onStop(owner: LifecycleOwner) {
        if (isSystemPickerActive) return
        if (_lockState.value == VaultLockState.UNLOCKED) {
            backgroundedElapsedMs = SystemClock.elapsedRealtime()
            scope.launch {
                val delaySec = authManager.getSecuritySettings().autoLockDelaySeconds
                if (delaySec <= 0) {
                    _lockState.value = VaultLockState.LOCKED
                }
            }
        }
    }

    override fun onStart(owner: LifecycleOwner) {
        val leftAt = backgroundedElapsedMs ?: return
        backgroundedElapsedMs = null
        if (isSystemPickerActive) {
            isSystemPickerActive = false
            return
        }
        scope.launch {
            if (_lockState.value == VaultLockState.UNLOCKED) {
                val delaySec = authManager.getSecuritySettings().autoLockDelaySeconds
                val elapsedSec = (SystemClock.elapsedRealtime() - leftAt) / 1000L
                if (elapsedSec >= delaySec) {
                    _lockState.value = VaultLockState.LOCKED
                }
            }
        }
    }
}
