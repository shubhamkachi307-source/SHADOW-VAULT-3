package com.example.ui

import android.net.Uri
import android.os.Build
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.DecryptedVaultNote
import com.example.data.VaultRepository
import com.example.data.local.AlbumEntity
import com.example.data.local.AlbumSummary
import com.example.data.local.MediaType
import com.example.data.local.SecurityLogEntity
import com.example.data.local.VaultItemEntity
import com.example.security.AuthManager
import com.example.security.BiometricCapabilities
import com.example.security.CryptoVaultManager
import com.example.security.PinVerifyResult
import com.example.security.SecuritySettings
import com.example.security.VaultSessionManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ImportProgress(
    val completed: Int,
    val total: Int
)

data class VaultDashboardStats(
    val totalItems: Int = 0,
    val photoCount: Int = 0,
    val videoCount: Int = 0,
    val albumCount: Int = 0,
    val noteCount: Int = 0,
    val starredCount: Int = 0,
    val photoBytes: Long = 0L,
    val videoBytes: Long = 0L,
    val totalEncryptedBytes: Long = 0L,
    val isHardwareBacked: Boolean = false
)

class VaultViewModel(
    private val vaultRepository: VaultRepository,
    private val authManager: AuthManager,
    private val cryptoVaultManager: CryptoVaultManager,
    private val sessionManager: VaultSessionManager
) : ViewModel() {

    val allItems: StateFlow<List<VaultItemEntity>> = vaultRepository.allItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val photos: StateFlow<List<VaultItemEntity>> = vaultRepository.photos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val videos: StateFlow<List<VaultItemEntity>> = vaultRepository.videos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val albums: StateFlow<List<AlbumSummary>> = vaultRepository.albums
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notes: StateFlow<List<DecryptedVaultNote>> = vaultRepository.notes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val securityLogs: StateFlow<List<SecurityLogEntity>> = vaultRepository.securityLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unreadSecurityAlerts: StateFlow<Int> = vaultRepository.unreadSecurityAlerts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val securitySettings: StateFlow<SecuritySettings> = authManager.securitySettingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SecuritySettings())

    val dashboardStats: StateFlow<VaultDashboardStats> = combine(
        vaultRepository.allItems,
        vaultRepository.albums,
        vaultRepository.notes
    ) { items, albumList, noteList ->
        val photoItems = items.filter { it.mediaType == MediaType.PHOTO }
        val videoItems = items.filter { it.mediaType == MediaType.VIDEO }
        val photoBytes = photoItems.sumOf { it.originalSizeBytes }
        val videoBytes = videoItems.sumOf { it.originalSizeBytes }
        VaultDashboardStats(
            totalItems = items.size,
            photoCount = photoItems.size,
            videoCount = videoItems.size,
            albumCount = albumList.size,
            noteCount = noteList.size,
            starredCount = items.count { it.isFavorite },
            photoBytes = photoBytes,
            videoBytes = videoBytes,
            totalEncryptedBytes = photoBytes + videoBytes,
            isHardwareBacked = cryptoVaultManager.isHardwareBacked()
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        VaultDashboardStats(isHardwareBacked = cryptoVaultManager.isHardwareBacked())
    )

    private val _importProgress = MutableStateFlow<ImportProgress?>(null)
    val importProgress: StateFlow<ImportProgress?> = _importProgress.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _latestRecoveryKey = MutableStateFlow<String?>(null)
    val latestRecoveryKey: StateFlow<String?> = _latestRecoveryKey.asStateFlow()

    fun observeAlbum(albumId: String): Flow<AlbumEntity?> = vaultRepository.observeAlbum(albumId)
    fun observeAlbumItems(albumId: String): Flow<List<VaultItemEntity>> = vaultRepository.observeAlbumItems(albumId)
    fun observeItem(itemId: String): Flow<VaultItemEntity?> = vaultRepository.observeItem(itemId)

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun clearLatestRecoveryKey() {
        _latestRecoveryKey.value = null
    }

    fun setSystemPickerActive(active: Boolean) {
        sessionManager.isSystemPickerActive = active
    }

    fun getBiometricCapabilities(): BiometricCapabilities = authManager.getBiometricCapabilities()

    fun importMedia(uris: List<Uri>, targetAlbumId: String? = null) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _importProgress.value = ImportProgress(0, uris.size)
            val summary = vaultRepository.importMediaUris(uris, targetAlbumId) { done, total ->
                _importProgress.value = ImportProgress(done, total)
            }
            _importProgress.value = null
            _statusMessage.value = when {
                summary.importedCount > 0 && summary.failedCount == 0 ->
                    "Encrypted ${summary.importedCount} item(s) into Shadow Vault. Originals untouched."
                summary.importedCount > 0 ->
                    "Encrypted ${summary.importedCount} item(s); ${summary.failedCount} failed."
                else ->
                    "Could not import selected media."
            }
        }
    }

    fun renameItem(itemId: String, newName: String) {
        viewModelScope.launch {
            vaultRepository.renameItem(itemId, newName)
            _statusMessage.value = "File renamed"
        }
    }

    fun toggleFavorite(itemId: String, favorite: Boolean) {
        viewModelScope.launch {
            vaultRepository.toggleFavorite(itemId, favorite)
        }
    }

    fun saveNote(noteId: String?, title: String, body: String, isPinned: Boolean) {
        if (title.isBlank() && body.isBlank()) return
        viewModelScope.launch {
            vaultRepository.saveEncryptedNote(
                noteId = noteId,
                title = title.ifBlank { "Untitled Note" },
                body = body,
                isPinned = isPinned
            )
            _statusMessage.value = "Encrypted note saved"
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            vaultRepository.deleteNote(noteId)
            _statusMessage.value = "Encrypted note deleted"
        }
    }

    fun acknowledgeSecurityAlerts() {
        viewModelScope.launch {
            vaultRepository.acknowledgeSecurityAlerts()
        }
    }

    fun clearSecurityLogs() {
        viewModelScope.launch {
            vaultRepository.clearSecurityLogs()
            _statusMessage.value = "Security audit log cleared"
        }
    }

    fun setStealthLockHeader(enabled: Boolean) {
        viewModelScope.launch {
            authManager.setStealthLockHeader(enabled)
            _statusMessage.value = if (enabled) {
                "Stealth lock header enabled"
            } else {
                "Stealth lock header disabled"
            }
        }
    }

    fun moveItemsToAlbum(itemIds: List<String>, albumId: String?) {
        viewModelScope.launch {
            vaultRepository.moveItemsToAlbum(itemIds, albumId)
            _statusMessage.value = if (albumId == null) {
                "Removed from album"
            } else {
                "Moved ${itemIds.size} item(s) to album"
            }
        }
    }

    fun deleteItems(itemIds: List<String>, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            vaultRepository.deleteItems(itemIds)
            _statusMessage.value = "Permanently deleted ${itemIds.size} encrypted item(s)"
            onDeleted()
        }
    }

    fun restoreItem(
        item: VaultItemEntity,
        deleteFromVault: Boolean,
        onRequiresSafDestination: (VaultItemEntity, Boolean) -> Unit,
        onCompleted: () -> Unit = {}
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            onRequiresSafDestination(item, deleteFromVault)
            return
        }
        viewModelScope.launch {
            val result = vaultRepository.restoreItemToGallery(item.id, deleteFromVault)
            result.onSuccess { folder ->
                _statusMessage.value = if (deleteFromVault) {
                    "Restored to $folder & removed from vault"
                } else {
                    "Restored decrypted copy to $folder"
                }
                onCompleted()
            }.onFailure { err ->
                _statusMessage.value = "Restore failed: ${err.message ?: "Unknown error"}"
            }
        }
    }

    fun restoreItemToUri(
        itemId: String,
        destinationUri: Uri,
        deleteFromVault: Boolean,
        onCompleted: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = vaultRepository.restoreItemToUri(itemId, destinationUri, deleteFromVault)
            result.onSuccess {
                _statusMessage.value = "Restored decrypted file to chosen location"
                onCompleted()
            }.onFailure { err ->
                _statusMessage.value = "Restore failed: ${err.message ?: "Unknown error"}"
            }
        }
    }

    fun createAlbum(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            vaultRepository.createAlbum(trimmed)
            _statusMessage.value = "Created album \"$trimmed\""
        }
    }

    fun renameAlbum(albumId: String, newName: String) {
        viewModelScope.launch {
            vaultRepository.renameAlbum(albumId, newName)
            _statusMessage.value = "Album renamed"
        }
    }

    fun deleteAlbum(albumId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            vaultRepository.deleteAlbum(albumId)
            _statusMessage.value = "Album deleted (media kept in vault)"
            onDeleted()
        }
    }

    fun toggleBiometric(activity: FragmentActivity, enable: Boolean) {
        if (!enable) {
            viewModelScope.launch {
                authManager.setBiometricEnabled(false)
                _statusMessage.value = "Biometric unlock disabled"
            }
            return
        }
        val caps = authManager.getBiometricCapabilities()
        if (!caps.isAvailable || !caps.isEnrolled) {
            _statusMessage.value = caps.statusMessage
            return
        }
        authManager.authenticateWithBiometric(
            activity = activity,
            title = "Verify Biometrics",
            subtitle = "Confirm to enable biometric unlock for Shadow Vault",
            negativeButtonText = "Cancel",
            onSuccess = {
                viewModelScope.launch {
                    authManager.setBiometricEnabled(true)
                    _statusMessage.value = "Biometric unlock enabled"
                }
            },
            onError = { msg -> _statusMessage.value = msg },
            onFallbackToPin = {}
        )
    }

    fun updateAutoLockDelay(seconds: Int) {
        viewModelScope.launch {
            authManager.setAutoLockDelaySeconds(seconds)
            _statusMessage.value = if (seconds == 0) {
                "Auto-lock set to Immediate"
            } else {
                "Auto-lock grace period set to ${seconds}s"
            }
        }
    }

    fun setScreenCaptureBlocked(blocked: Boolean) {
        viewModelScope.launch {
            authManager.setScreenCaptureBlocked(blocked)
            _statusMessage.value = if (blocked) {
                "Screen capture protection enabled"
            } else {
                "Screen capture protection disabled"
            }
        }
    }

    fun changePin(currentPin: String, newPin: String, confirmPin: String, onSuccess: () -> Unit) {
        if (newPin.length != 6 || !newPin.all { it.isDigit() }) {
            _statusMessage.value = "New PIN must be 6 digits"
            return
        }
        if (newPin != confirmPin) {
            _statusMessage.value = "New PINs do not match"
            return
        }
        viewModelScope.launch {
            when (val verify = authManager.verifyPin(currentPin)) {
                is PinVerifyResult.Success -> {
                    authManager.updatePin(newPin)
                    _statusMessage.value = "Vault PIN updated securely"
                    onSuccess()
                }
                is PinVerifyResult.Invalid -> {
                    _statusMessage.value = "Current PIN is incorrect"
                }
                is PinVerifyResult.LockedOut -> {
                    _statusMessage.value = "Locked out for ${verify.remainingSeconds}s"
                }
            }
        }
    }

    fun regenerateRecoveryKey() {
        viewModelScope.launch {
            val newKey = authManager.regenerateRecoveryKey()
            _latestRecoveryKey.value = newKey
        }
    }

    fun updateSecurityQuestion(question: String, answer: String, onSuccess: () -> Unit) {
        if (question.isBlank() || answer.isBlank()) {
            _statusMessage.value = "Question and answer cannot be blank"
            return
        }
        viewModelScope.launch {
            authManager.updateSecurityQuestion(question, answer)
            _statusMessage.value = "Offline security question updated"
            onSuccess()
        }
    }

    fun lockVaultNow() {
        sessionManager.lockNow()
    }

    class Factory(
        private val vaultRepository: VaultRepository,
        private val authManager: AuthManager,
        private val cryptoVaultManager: CryptoVaultManager,
        private val sessionManager: VaultSessionManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return VaultViewModel(
                vaultRepository = vaultRepository,
                authManager = authManager,
                cryptoVaultManager = cryptoVaultManager,
                sessionManager = sessionManager
            ) as T
        }
    }
}
