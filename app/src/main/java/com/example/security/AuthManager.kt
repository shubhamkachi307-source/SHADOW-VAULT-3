package com.example.security

import android.content.Context
import android.content.pm.PackageManager
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private val Context.authDataStore: DataStore<Preferences> by preferencesDataStore(name = "shadow_vault_auth")

data class BiometricCapabilities(
    val isAvailable: Boolean,
    val isEnrolled: Boolean,
    val hasFingerprintHardware: Boolean,
    val hasFaceHardware: Boolean,
    val hasIrisHardware: Boolean,
    val statusMessage: String
)

data class SecuritySettings(
    val isPinConfigured: Boolean = false,
    val isBiometricEnabled: Boolean = false,
    val autoLockDelaySeconds: Int = 0, // 0 = lock immediately on background
    val screenCaptureBlocked: Boolean = true,
    val stealthLockHeader: Boolean = false,
    val hasSecurityQuestion: Boolean = false,
    val securityQuestionText: String = "",
    val failedAttempts: Int = 0,
    val lockoutUntilEpochMs: Long = 0L
)

sealed class PinVerifyResult {
    data object Success : PinVerifyResult()
    data class Invalid(val remainingBeforeCooldown: Int) : PinVerifyResult()
    data class LockedOut(val remainingSeconds: Long) : PinVerifyResult()
}

class AuthManager(
    private val context: Context,
    private val cryptoVaultManager: CryptoVaultManager
) {
    companion object {
        private const val PBKDF2_ALGO = "PBKDF2WithHmacSHA256"
        private const val PBKDF2_ITERATIONS = 120_000
        private const val KEY_LENGTH_BITS = 256
        private const val MAX_FREE_ATTEMPTS = 5
        private const val RECOVERY_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

        private val KEY_PIN_HASH = stringPreferencesKey("enc_pin_hash")
        private val KEY_PIN_SALT = stringPreferencesKey("enc_pin_salt")
        private val KEY_RECOVERY_HASH = stringPreferencesKey("enc_recovery_hash")
        private val KEY_RECOVERY_SALT = stringPreferencesKey("enc_recovery_salt")
        private val KEY_SEC_QUESTION = stringPreferencesKey("enc_sec_question")
        private val KEY_SEC_ANSWER_HASH = stringPreferencesKey("enc_sec_answer_hash")
        private val KEY_SEC_ANSWER_SALT = stringPreferencesKey("enc_sec_answer_salt")
        private val KEY_BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        private val KEY_AUTO_LOCK_SECONDS = intPreferencesKey("auto_lock_seconds")
        private val KEY_SCREEN_SECURE = booleanPreferencesKey("screen_capture_blocked")
        private val KEY_STEALTH_LOCK = booleanPreferencesKey("stealth_lock_header")
        private val KEY_FAILED_ATTEMPTS = intPreferencesKey("failed_attempts")
        private val KEY_LOCKOUT_UNTIL = longPreferencesKey("lockout_until_ms")
    }

    val securitySettingsFlow: Flow<SecuritySettings> = context.authDataStore.data.map { prefs ->
        val encryptedQuestion = prefs[KEY_SEC_QUESTION]
        val questionText = if (encryptedQuestion != null) {
            runCatching { decryptText(encryptedQuestion) }.getOrDefault("")
        } else {
            ""
        }
        SecuritySettings(
            isPinConfigured = prefs[KEY_PIN_HASH] != null && prefs[KEY_PIN_SALT] != null,
            isBiometricEnabled = prefs[KEY_BIOMETRIC_ENABLED] ?: false,
            autoLockDelaySeconds = prefs[KEY_AUTO_LOCK_SECONDS] ?: 0,
            screenCaptureBlocked = prefs[KEY_SCREEN_SECURE] ?: true,
            stealthLockHeader = prefs[KEY_STEALTH_LOCK] ?: false,
            hasSecurityQuestion = prefs[KEY_SEC_ANSWER_HASH] != null && questionText.isNotBlank(),
            securityQuestionText = questionText,
            failedAttempts = prefs[KEY_FAILED_ATTEMPTS] ?: 0,
            lockoutUntilEpochMs = prefs[KEY_LOCKOUT_UNTIL] ?: 0L
        )
    }

    suspend fun getSecuritySettings(): SecuritySettings = securitySettingsFlow.first()

    suspend fun isPinConfigured(): Boolean = getSecuritySettings().isPinConfigured

    /**
     * Generates a cryptographically random 24-character recovery key formatted as
     * XXXX-XXXX-XXXX-XXXX-XXXX-XXXX.
     */
    fun generateRecoveryKey(): String {
        val random = SecureRandom()
        val raw = buildString(24) {
            repeat(24) {
                append(RECOVERY_ALPHABET[random.nextInt(RECOVERY_ALPHABET.length)])
            }
        }
        return raw.chunked(4).joinToString("-")
    }

    /**
     * Stores PBKDF2-HMAC-SHA256 salted hashes (never plaintext) wrapped with Keystore AES-256-GCM.
     */
    suspend fun configurePinAndRecovery(
        pin: String,
        recoveryKey: String,
        securityQuestion: String?,
        securityAnswer: String?
    ) = withContext(Dispatchers.Default) {
        require(pin.length == 6 && pin.all { it.isDigit() }) { "PIN must be exactly 6 digits" }
        val normalizedRecovery = normalizeSecret(recoveryKey)
        require(normalizedRecovery.length >= 16) { "Invalid recovery key" }

        val pinSalt = cryptoVaultManager.generateSalt()
        val pinHash = pbkdf2(pin.toCharArray(), pinSalt)

        val recoverySalt = cryptoVaultManager.generateSalt()
        val recoveryHash = pbkdf2(normalizedRecovery.toCharArray(), recoverySalt)

        val hasQuestion = !securityQuestion.isNullOrBlank() && !securityAnswer.isNullOrBlank()
        val qAnswerSalt = if (hasQuestion) cryptoVaultManager.generateSalt() else null
        val qAnswerHash = if (hasQuestion && qAnswerSalt != null) {
            pbkdf2(securityAnswer!!.trim().lowercase().toCharArray(), qAnswerSalt)
        } else null

        context.authDataStore.edit { prefs ->
            prefs[KEY_PIN_SALT] = encryptBytesToB64(pinSalt)
            prefs[KEY_PIN_HASH] = encryptBytesToB64(pinHash)
            prefs[KEY_RECOVERY_SALT] = encryptBytesToB64(recoverySalt)
            prefs[KEY_RECOVERY_HASH] = encryptBytesToB64(recoveryHash)
            if (hasQuestion && qAnswerSalt != null && qAnswerHash != null) {
                prefs[KEY_SEC_QUESTION] = encryptText(securityQuestion!!.trim())
                prefs[KEY_SEC_ANSWER_SALT] = encryptBytesToB64(qAnswerSalt)
                prefs[KEY_SEC_ANSWER_HASH] = encryptBytesToB64(qAnswerHash)
            } else {
                prefs.remove(KEY_SEC_QUESTION)
                prefs.remove(KEY_SEC_ANSWER_SALT)
                prefs.remove(KEY_SEC_ANSWER_HASH)
            }
            prefs[KEY_FAILED_ATTEMPTS] = 0
            prefs[KEY_LOCKOUT_UNTIL] = 0L
        }
    }

    suspend fun updatePin(newPin: String) = withContext(Dispatchers.Default) {
        require(newPin.length == 6 && newPin.all { it.isDigit() }) { "PIN must be 6 digits" }
        val pinSalt = cryptoVaultManager.generateSalt()
        val pinHash = pbkdf2(newPin.toCharArray(), pinSalt)
        context.authDataStore.edit { prefs ->
            prefs[KEY_PIN_SALT] = encryptBytesToB64(pinSalt)
            prefs[KEY_PIN_HASH] = encryptBytesToB64(pinHash)
            prefs[KEY_FAILED_ATTEMPTS] = 0
            prefs[KEY_LOCKOUT_UNTIL] = 0L
        }
    }

    suspend fun regenerateRecoveryKey(): String = withContext(Dispatchers.Default) {
        val newKey = generateRecoveryKey()
        val salt = cryptoVaultManager.generateSalt()
        val hash = pbkdf2(normalizeSecret(newKey).toCharArray(), salt)
        context.authDataStore.edit { prefs ->
            prefs[KEY_RECOVERY_SALT] = encryptBytesToB64(salt)
            prefs[KEY_RECOVERY_HASH] = encryptBytesToB64(hash)
        }
        newKey
    }

    suspend fun updateSecurityQuestion(question: String, answer: String) = withContext(Dispatchers.Default) {
        require(question.isNotBlank() && answer.isNotBlank())
        val salt = cryptoVaultManager.generateSalt()
        val hash = pbkdf2(answer.trim().lowercase().toCharArray(), salt)
        context.authDataStore.edit { prefs ->
            prefs[KEY_SEC_QUESTION] = encryptText(question.trim())
            prefs[KEY_SEC_ANSWER_SALT] = encryptBytesToB64(salt)
            prefs[KEY_SEC_ANSWER_HASH] = encryptBytesToB64(hash)
        }
    }

    suspend fun verifyPin(pin: String): PinVerifyResult = withContext(Dispatchers.Default) {
        val prefs = context.authDataStore.data.first()
        val now = System.currentTimeMillis()
        val lockoutUntil = prefs[KEY_LOCKOUT_UNTIL] ?: 0L
        if (lockoutUntil > now) {
            val remaining = ((lockoutUntil - now) / 1000L).coerceAtLeast(1L)
            return@withContext PinVerifyResult.LockedOut(remaining)
        }

        val saltEnc = prefs[KEY_PIN_SALT] ?: return@withContext PinVerifyResult.Invalid(MAX_FREE_ATTEMPTS)
        val hashEnc = prefs[KEY_PIN_HASH] ?: return@withContext PinVerifyResult.Invalid(MAX_FREE_ATTEMPTS)

        val salt = decryptB64ToBytes(saltEnc)
        val expectedHash = decryptB64ToBytes(hashEnc)
        val candidateHash = pbkdf2(pin.toCharArray(), salt)

        val matched = MessageDigest.isEqual(expectedHash, candidateHash)
        if (matched) {
            context.authDataStore.edit {
                it[KEY_FAILED_ATTEMPTS] = 0
                it[KEY_LOCKOUT_UNTIL] = 0L
            }
            PinVerifyResult.Success
        } else {
            val nextAttempts = (prefs[KEY_FAILED_ATTEMPTS] ?: 0) + 1
            val cooldownSec = when {
                nextAttempts >= 10 -> 120L
                nextAttempts >= 8 -> 60L
                nextAttempts >= MAX_FREE_ATTEMPTS -> 30L
                else -> 0L
            }
            context.authDataStore.edit {
                it[KEY_FAILED_ATTEMPTS] = nextAttempts
                if (cooldownSec > 0L) {
                    it[KEY_LOCKOUT_UNTIL] = now + cooldownSec * 1000L
                }
            }
            if (cooldownSec > 0L) {
                PinVerifyResult.LockedOut(cooldownSec)
            } else {
                PinVerifyResult.Invalid((MAX_FREE_ATTEMPTS - nextAttempts).coerceAtLeast(1))
            }
        }
    }

    suspend fun verifyRecoveryKey(candidateKey: String): Boolean = withContext(Dispatchers.Default) {
        val prefs = context.authDataStore.data.first()
        val saltEnc = prefs[KEY_RECOVERY_SALT] ?: return@withContext false
        val hashEnc = prefs[KEY_RECOVERY_HASH] ?: return@withContext false
        val salt = decryptB64ToBytes(saltEnc)
        val expected = decryptB64ToBytes(hashEnc)
        val candidateHash = pbkdf2(normalizeSecret(candidateKey).toCharArray(), salt)
        MessageDigest.isEqual(expected, candidateHash)
    }

    suspend fun verifySecurityAnswer(candidateAnswer: String): Boolean = withContext(Dispatchers.Default) {
        val prefs = context.authDataStore.data.first()
        val saltEnc = prefs[KEY_SEC_ANSWER_SALT] ?: return@withContext false
        val hashEnc = prefs[KEY_SEC_ANSWER_HASH] ?: return@withContext false
        val salt = decryptB64ToBytes(saltEnc)
        val expected = decryptB64ToBytes(hashEnc)
        val candidateHash = pbkdf2(candidateAnswer.trim().lowercase().toCharArray(), salt)
        MessageDigest.isEqual(expected, candidateHash)
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.authDataStore.edit { it[KEY_BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setAutoLockDelaySeconds(seconds: Int) {
        context.authDataStore.edit { it[KEY_AUTO_LOCK_SECONDS] = seconds }
    }

    suspend fun setScreenCaptureBlocked(blocked: Boolean) {
        context.authDataStore.edit { it[KEY_SCREEN_SECURE] = blocked }
    }

    suspend fun setStealthLockHeader(enabled: Boolean) {
        context.authDataStore.edit { it[KEY_STEALTH_LOCK] = enabled }
    }

    /**
     * Checks genuine device biometric capabilities without claiming face recognition
     * unless the device actually reports face hardware and enrolled biometrics.
     */
    fun getBiometricCapabilities(): BiometricCapabilities {
        val pm = context.packageManager
        val hasFingerprint = pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
        val hasFace = pm.hasSystemFeature(PackageManager.FEATURE_FACE)
        val hasIris = pm.hasSystemFeature(PackageManager.FEATURE_IRIS)

        val biometricManager = BiometricManager.from(context)
        val authStatus = biometricManager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK
        )

        return when (authStatus) {
            BiometricManager.BIOMETRIC_SUCCESS -> {
                val modalities = buildList {
                    if (hasFingerprint) add("Fingerprint")
                    if (hasFace) add("Face")
                    if (hasIris) add("Iris")
                    if (isEmpty()) add("System Biometrics")
                }.joinToString(" & ")
                BiometricCapabilities(
                    isAvailable = true,
                    isEnrolled = true,
                    hasFingerprintHardware = hasFingerprint,
                    hasFaceHardware = hasFace,
                    hasIrisHardware = hasIris,
                    statusMessage = "$modalities ready via Android BiometricPrompt"
                )
            }
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricCapabilities(
                isAvailable = hasFingerprint || hasFace || hasIris,
                isEnrolled = false,
                hasFingerprintHardware = hasFingerprint,
                hasFaceHardware = hasFace,
                hasIrisHardware = hasIris,
                statusMessage = "Biometric hardware detected, but no fingerprint or face is enrolled in device Settings"
            )
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE,
            BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED -> BiometricCapabilities(
                isAvailable = false,
                isEnrolled = false,
                hasFingerprintHardware = false,
                hasFaceHardware = false,
                hasIrisHardware = false,
                statusMessage = "Biometric hardware is not available on this device"
            )
            else -> BiometricCapabilities(
                isAvailable = false,
                isEnrolled = false,
                hasFingerprintHardware = hasFingerprint,
                hasFaceHardware = hasFace,
                hasIrisHardware = hasIris,
                statusMessage = "Biometric sensor temporarily unavailable"
            )
        }
    }

    fun authenticateWithBiometric(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        negativeButtonText: String = "Use 6-Digit PIN",
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
        onFallbackToPin: () -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                if (errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                    errorCode == BiometricPrompt.ERROR_USER_CANCELED
                ) {
                    onFallbackToPin()
                } else {
                    onError(errString.toString())
                }
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                onError("Biometric not recognized. Try again or use your PIN.")
            }
        }

        val prompt = BiometricPrompt(activity, executor, callback)
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButtonText(negativeButtonText)
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK
            )
            .build()

        prompt.authenticate(promptInfo)
    }

    private fun pbkdf2(chars: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(chars, salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance(PBKDF2_ALGO).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun normalizeSecret(input: String): String =
        input.uppercase().replace("-", "").replace(" ", "").trim()

    private fun encryptBytesToB64(plain: ByteArray): String {
        val encrypted = cryptoVaultManager.encryptBytes(plain)
        return Base64.encodeToString(encrypted, Base64.NO_WRAP)
    }

    private fun decryptB64ToBytes(encoded: String): ByteArray {
        val encrypted = Base64.decode(encoded, Base64.NO_WRAP)
        return cryptoVaultManager.decryptBytes(encrypted)
    }

    private fun encryptText(text: String): String =
        encryptBytesToB64(text.toByteArray(Charsets.UTF_8))

    private fun decryptText(encoded: String): String =
        String(decryptB64ToBytes(encoded), Charsets.UTF_8)
}
