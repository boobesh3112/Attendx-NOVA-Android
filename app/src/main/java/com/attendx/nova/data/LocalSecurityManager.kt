package com.attendx.nova.data

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.attendx.nova.model.SecuritySetupState
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

/**
 * Pure-JVM cryptographic verifier for PINs and lock patterns.
 * - Uses PBKDF2WithHmacSHA256 (120,000 iterations) with a 16-byte SecureRandom salt.
 * - Verifies in constant time via MessageDigest.isEqual.
 * - Never stores, returns, or logs plaintext PINs or patterns.
 */
object CredentialVerifier {
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private val rng = SecureRandom()

    data class HashedSecret(val saltBase64: String, val hashBase64: String)

    fun hashPin(pin: String, iterations: Int = ITERATIONS): HashedSecret {
        val salt = ByteArray(SALT_BYTES).also(rng::nextBytes)
        val hash = derive(pin.toCharArray(), salt, iterations)
        return HashedSecret(
            saltBase64 = encodeB64(salt),
            hashBase64 = encodeB64(hash)
        )
    }

    fun verifyPin(pin: String, saltBase64: String, hashBase64: String, iterations: Int = ITERATIONS): Boolean {
        if (saltBase64.isBlank() || hashBase64.isBlank()) return false
        return runCatching {
            val salt = decodeB64(saltBase64)
            val expected = decodeB64(hashBase64)
            val actual = derive(pin.toCharArray(), salt, iterations)
            MessageDigest.isEqual(expected, actual)
        }.getOrDefault(false)
    }

    val SUPPORTED_PIN_LENGTHS = listOf(4, 6)

    fun isSupportedPinLength(length: Int): Boolean = length in SUPPORTED_PIN_LENGTHS

    fun encodePattern(nodes: List<Int>): String = nodes.joinToString("-")

    fun validateNewPin(pin: String, confirm: String, expectedLength: Int? = null): String? {
        if (expectedLength != null && !isSupportedPinLength(expectedLength)) {
            return "Choose either a 4-digit or 6-digit PIN."
        }
        val targetLength = expectedLength ?: if (isSupportedPinLength(pin.length)) pin.length else null
        if (targetLength == null || pin.length != targetLength || !pin.all { it.isDigit() }) {
            return if (expectedLength != null) {
                "PIN must be exactly $expectedLength digits."
            } else {
                "PIN must be exactly 4 or 6 digits."
            }
        }
        if (confirm.length != targetLength || pin != confirm) {
            return "PINs do not match."
        }
        return null
    }

    fun isWeakPin(pin: String): Boolean {
        if (pin.length < 4) return true
        val allSame = pin.all { it == pin[0] }
        val ascending = pin.zipWithNext().all { (a, b) -> b - a == 1 }
        val descending = pin.zipWithNext().all { (a, b) -> a - b == 1 }
        return allSame || ascending || descending
    }

    fun validateNewPattern(nodes: List<Int>): String? {
        if (nodes.size < 4) return "Connect at least 4 dots."
        if (nodes.any { it !in 0..8 }) return "Invalid pattern node."
        if (nodes.distinct().size != nodes.size) return "Each dot can only be used once."
        return null
    }

    fun computeLockoutDurationMs(failedAttempts: Int): Long = when {
        failedAttempts < 5 -> 0L
        failedAttempts < 8 -> 30_000L
        failedAttempts < 10 -> 120_000L
        else -> 300_000L
    }

    fun computeRecoveryLockoutDurationMs(failedAttempts: Int): Long = when {
        failedAttempts < 3 -> 0L
        failedAttempts < 5 -> 30_000L
        failedAttempts < 7 -> 120_000L
        else -> 300_000L
    }

    private fun derive(secret: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(secret, salt, iterations, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            secret.fill('\u0000')
        }
    }

    private fun encodeB64(bytes: ByteArray): String =
        java.util.Base64.getEncoder().encodeToString(bytes)

    private fun decodeB64(text: String): ByteArray =
        java.util.Base64.getDecoder().decode(text)
}

enum class PinSetupStage {
    CREATE,
    CONFIRM
}

/**
 * Shared state machine for creating, changing, or resetting an app PIN across Onboarding and
 * Settings. Never defaults silently to 4 or 6 digits; clears incomplete entries on length switch.
 */
data class PinSetupState(
    val selectedLength: Int? = null,
    val stage: PinSetupStage = PinSetupStage.CREATE,
    val firstPin: String = "",
    val activePin: String = "",
    val errorMessage: String? = null,
    val warningMessage: String? = null,
    val lengthChangedNotice: String? = null
) {
    val canSubmit: Boolean
        get() = selectedLength != null && activePin.length == selectedLength

    val instructionText: String
        get() = when {
            selectedLength == null -> "Choose 4 digits or 6 digits above before entering your PIN."
            stage == PinSetupStage.CREATE -> "Enter your $selectedLength-digit PIN"
            else -> "Re-enter your $selectedLength-digit PIN to confirm"
        }

    val submitLabel: String
        get() = if (stage == PinSetupStage.CREATE) "Next: Confirm PIN" else "Save PIN"

    fun selectLength(length: Int): PinSetupState {
        if (!CredentialVerifier.isSupportedPinLength(length)) return this
        if (selectedLength == length) return this
        val hadEntries = firstPin.isNotEmpty() || activePin.isNotEmpty() || stage == PinSetupStage.CONFIRM
        return copy(
            selectedLength = length,
            stage = PinSetupStage.CREATE,
            firstPin = "",
            activePin = "",
            errorMessage = null,
            warningMessage = null,
            lengthChangedNotice = if (hadEntries) {
                "PIN entries cleared after switching to $length digits."
            } else {
                null
            }
        )
    }

    fun updateInput(raw: String): PinSetupState {
        val len = selectedLength ?: return this
        val sanitized = raw.filter { it.isDigit() }.take(len)
        val weak = if (stage == PinSetupStage.CREATE && sanitized.length == len && CredentialVerifier.isWeakPin(sanitized)) {
            "Warning: simple or repeated PINs are easier to guess."
        } else {
            null
        }
        return copy(
            activePin = sanitized,
            errorMessage = null,
            warningMessage = weak,
            lengthChangedNotice = null
        )
    }

    fun advanceOrSave(
        onSave: (pin: String, confirm: String, expectedLength: Int) -> String?
    ): Pair<PinSetupState, Boolean> {
        val len = selectedLength
            ?: return copy(errorMessage = "Choose 4 digits or 6 digits first.") to false

        return if (stage == PinSetupStage.CREATE) {
            if (activePin.length != len) {
                copy(errorMessage = "Enter your $len-digit PIN.") to false
            } else {
                copy(
                    stage = PinSetupStage.CONFIRM,
                    firstPin = activePin,
                    activePin = "",
                    errorMessage = null,
                    warningMessage = null,
                    lengthChangedNotice = null
                ) to false
            }
        } else {
            if (activePin.length != len) {
                return copy(errorMessage = "Enter all $len digits to confirm.") to false
            }
            if (activePin != firstPin) {
                return copy(
                    stage = PinSetupStage.CREATE,
                    firstPin = "",
                    activePin = "",
                    errorMessage = "PINs do not match. Enter your $len-digit PIN again.",
                    warningMessage = null,
                    lengthChangedNotice = null
                ) to false
            }
            val persistError = onSave(firstPin, activePin, len)
            if (persistError != null) {
                copy(
                    stage = PinSetupStage.CREATE,
                    firstPin = "",
                    activePin = "",
                    errorMessage = persistError,
                    warningMessage = null,
                    lengthChangedNotice = null
                ) to false
            } else {
                PinSetupState(selectedLength = len) to true
            }
        }
    }
}

enum class PinChangeStage {
    VERIFY_CURRENT,
    NEW_PIN
}

/**
 * Pure policy determining which verified recovery mechanism is genuinely available for the
 * current session. Never claims recovery or bypass support for local-only accounts.
 */
object PinRecoveryPolicy {
    fun resolve(
        session: com.attendx.nova.model.AuthSession,
        configStatus: com.attendx.nova.model.AuthProviderConfigStatus
    ): com.attendx.nova.model.PinRecoveryAvailability {
        return when {
            session.isCloudAuthenticated &&
                session.mode == com.attendx.nova.model.AuthMode.GOOGLE_FIREBASE &&
                session.userId.isNotBlank() &&
                configStatus.googleSignInConfigured -> {
                com.attendx.nova.model.PinRecoveryAvailability(
                    method = com.attendx.nova.model.PinRecoveryMethod.GOOGLE_REAUTH,
                    title = "Verify with Google",
                    description = "Re-verify your linked Google account to reset only your local App PIN. " +
                        "All attendance records, students, timetable, profile, and settings remain untouched.",
                    maskedTarget = maskEmail(session.email)
                )
            }
            session.isCloudAuthenticated &&
                session.mode == com.attendx.nova.model.AuthMode.PHONE_FIREBASE &&
                session.userId.isNotBlank() &&
                session.phoneNumber.isNotBlank() &&
                configStatus.firebaseConfigured -> {
                com.attendx.nova.model.PinRecoveryAvailability(
                    method = com.attendx.nova.model.PinRecoveryMethod.PHONE_SMS_REAUTH,
                    title = "Verify with SMS Code",
                    description = "Confirm a verification code sent to your linked phone number to reset only your local App PIN. " +
                        "All attendance records, students, timetable, profile, and settings remain untouched.",
                    maskedTarget = PhoneRegionHelper.maskInternationalPhone(session.phoneNumber)
                )
            }
            else -> {
                com.attendx.nova.model.PinRecoveryAvailability(
                    method = com.attendx.nova.model.PinRecoveryMethod.NONE,
                    title = "No Verified Recovery Method",
                    description = "This workspace has no linked cloud sign-in provider configured for PIN recovery. " +
                        "For your security, AttendX Nova cannot bypass your PIN without verified proof of identity.\n\n" +
                        "Your local attendance data is not encrypted by the PIN. You can switch accounts without deleting saved records, " +
                        "or clear app storage in Android Settings if you are permanently locked out."
                )
            }
        }
    }

    internal fun maskEmail(raw: String): String {
        val clean = raw.trim()
        val at = clean.indexOf('@')
        if (at <= 0 || at >= clean.length - 1) return clean
        val local = clean.substring(0, at)
        val domain = clean.substring(at)
        val visible = local.take(if (local.length <= 2) 1 else 2)
        return "$visible${"•".repeat((local.length - visible.length).coerceIn(2, 5))}$domain"
    }
}

/**
 * Wraps verifier blobs with Android Keystore AES-256-GCM encryption when running on Android.
 * Falls back cleanly only if AndroidKeyStore is absent (e.g. JVM unit tests), keeping PBKDF2
 * hashing intact — plaintext secrets are NEVER stored in any mode.
 */
object KeystoreEnvelope {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "attendx_nova_security_wrap_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_PREFIX = "ks1:"

    fun encrypt(plain: String): String {
        return runCatching {
            val key = getOrCreateKey() ?: return plain
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(1 + iv.size + ct.size)
            combined[0] = iv.size.toByte()
            System.arraycopy(iv, 0, combined, 1, iv.size)
            System.arraycopy(ct, 0, combined, 1 + iv.size, ct.size)
            IV_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
        }.getOrElse { plain }
    }

    fun decrypt(stored: String): String? {
        if (!stored.startsWith(IV_PREFIX)) return stored
        return runCatching {
            val key = getExistingKey() ?: return null
            val combined = Base64.decode(stored.removePrefix(IV_PREFIX), Base64.NO_WRAP)
            val ivLen = combined[0].toInt() and 0xFF
            if (ivLen <= 0 || 1 + ivLen >= combined.size) return null
            val iv = combined.copyOfRange(1, 1 + ivLen)
            val ct = combined.copyOfRange(1 + ivLen, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            String(cipher.doFinal(ct), Charsets.UTF_8)
        }.getOrNull()
    }

    private fun getExistingKey(): SecretKey? {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        return ks.getKey(KEY_ALIAS, null) as? SecretKey
    }

    private fun getOrCreateKey(): SecretKey? {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        gen.init(spec)
        return gen.generateKey()
    }
}

sealed interface BiometricPromptOutcome {
    data object Succeeded : BiometricPromptOutcome
    data object Cancelled : BiometricPromptOutcome
    data class Lockout(val message: String) : BiometricPromptOutcome
    data class Error(val message: String) : BiometricPromptOutcome
}

/**
 * Manages device-local security state in `attendx_security_private.xml`, which is explicitly
 * excluded from Android Auto Backup, device transfer, JSON backups, and logs.
 */
class LocalSecurityManager(
    context: Context,
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        SECURITY_PREFS_NAME,
        Context.MODE_PRIVATE
    )
) {

    fun loadState(): SecuritySetupState {
        val hasPin = !prefs.getString(KEY_PIN_SALT, null).isNullOrBlank() &&
            !prefs.getString(KEY_PIN_HASH, null).isNullOrBlank()
        val storedLen = if (hasPin) prefs.getInt(KEY_PIN_LENGTH, 0).takeIf { it in 4..6 } else null
        val hasPattern = !prefs.getString(KEY_PAT_SALT, null).isNullOrBlank() &&
            !prefs.getString(KEY_PAT_HASH, null).isNullOrBlank()
        return SecuritySetupState(
            pinConfigured = hasPin,
            pinLength = storedLen,
            patternConfigured = hasPattern,
            biometricEnabled = prefs.getBoolean(KEY_BIO_ENABLED, false),
            biometricFallbackAcknowledged = prefs.getBoolean(KEY_BIO_FALLBACK_ACK, false),
            failedPinAttempts = prefs.getInt(KEY_FAILED_ATTEMPTS, 0),
            lockedUntilMs = prefs.getLong(KEY_LOCKED_UNTIL, 0L),
            recoveryFailedAttempts = prefs.getInt(KEY_RECOVERY_FAILED_ATTEMPTS, 0),
            recoveryLockedUntilMs = prefs.getLong(KEY_RECOVERY_LOCKED_UNTIL, 0L),
            pinUpdatedAtMs = prefs.getLong(KEY_PIN_UPDATED_AT, 0L)
        )
    }

    /**
     * Atomically writes the salted PBKDF2 PIN verifier, salt, and length metadata in a single
     * SharedPreferences commit(). Returns an error message without altering the existing PIN if
     * validation or storage fails.
     */
    fun setPin(
        pin: String,
        confirm: String,
        expectedLength: Int? = null,
        nowMs: Long = System.currentTimeMillis()
    ): String? {
        CredentialVerifier.validateNewPin(pin, confirm, expectedLength)?.let { return it }
        return writePinAtomically(pin = pin, nowMs = nowMs, clearRecoveryThrottle = false)
    }

    /**
     * Atomically replaces an existing PIN after re-verifying the current PIN.
     * Supports switching length in either direction (4 -> 6, 6 -> 4, legacy 5 -> 4/6).
     * Leaves the existing PIN untouched on wrong current PIN, mismatch, or save failure.
     */
    fun changePinWithVerification(
        currentPin: String,
        newPin: String,
        confirm: String,
        expectedLength: Int,
        nowMs: Long = System.currentTimeMillis()
    ): String? {
        val currentState = loadState()
        if (currentState.pinConfigured) {
            if (currentState.isLockedOut(nowMs)) {
                return "Too many attempts. Try again in ${currentState.lockoutRemainingSeconds(nowMs)}s."
            }
            val (ok, updated) = verifyPin(currentPin, nowMs = nowMs)
            if (!ok) {
                return if (updated.isLockedOut(nowMs)) {
                    "Too many attempts. Try again in ${updated.lockoutRemainingSeconds(nowMs)}s."
                } else {
                    "Incorrect current PIN."
                }
            }
        }
        CredentialVerifier.validateNewPin(newPin, confirm, expectedLength)?.let { return it }
        return writePinAtomically(pin = newPin, nowMs = nowMs, clearRecoveryThrottle = false)
    }

    /**
     * Atomically replaces only the local App PIN after verified cloud identity reauthentication.
     * Never clears attendance records, students, timetable, profile, settings, pattern, or biometrics.
     */
    fun resetPinAfterRecovery(
        newPin: String,
        confirm: String,
        expectedLength: Int,
        nowMs: Long = System.currentTimeMillis()
    ): String? {
        if (!CredentialVerifier.isSupportedPinLength(expectedLength)) {
            return "Choose either a 4-digit or 6-digit PIN."
        }
        CredentialVerifier.validateNewPin(newPin, confirm, expectedLength)?.let { return it }
        return writePinAtomically(pin = newPin, nowMs = nowMs, clearRecoveryThrottle = true)
    }

    private fun writePinAtomically(
        pin: String,
        nowMs: Long,
        clearRecoveryThrottle: Boolean
    ): String? {
        return try {
            val hashed = CredentialVerifier.hashPin(pin)
            val saved = prefs.edit().apply {
                putString(KEY_PIN_SALT, KeystoreEnvelope.encrypt(hashed.saltBase64))
                putString(KEY_PIN_HASH, KeystoreEnvelope.encrypt(hashed.hashBase64))
                putInt(KEY_PIN_LENGTH, pin.length)
                putInt(KEY_FAILED_ATTEMPTS, 0)
                putLong(KEY_LOCKED_UNTIL, 0L)
                if (clearRecoveryThrottle) {
                    putInt(KEY_RECOVERY_FAILED_ATTEMPTS, 0)
                    putLong(KEY_RECOVERY_LOCKED_UNTIL, 0L)
                }
                putLong(KEY_PIN_UPDATED_AT, nowMs)
            }.commit()
            if (saved) null else "Could not save your new PIN. Your existing PIN is still active."
        } catch (_: Exception) {
            "Could not save your new PIN. Your existing PIN is still active."
        }
    }

    /** Records a verified or failed Forgot-PIN identity check for progressive throttling. */
    fun recordRecoveryAttemptResult(
        verified: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): SecuritySetupState {
        val current = loadState()
        if (verified) {
            prefs.edit()
                .putInt(KEY_RECOVERY_FAILED_ATTEMPTS, 0)
                .putLong(KEY_RECOVERY_LOCKED_UNTIL, 0L)
                .commit()
        } else {
            val attempts = current.recoveryFailedAttempts + 1
            val lockDuration = CredentialVerifier.computeRecoveryLockoutDurationMs(attempts)
            prefs.edit()
                .putInt(KEY_RECOVERY_FAILED_ATTEMPTS, attempts)
                .putLong(KEY_RECOVERY_LOCKED_UNTIL, if (lockDuration > 0L) nowMs + lockDuration else 0L)
                .commit()
        }
        return loadState()
    }

    fun verifyPin(pin: String, nowMs: Long = System.currentTimeMillis()): Pair<Boolean, SecuritySetupState> {
        val current = loadState()
        if (!current.pinConfigured) return false to current
        if (current.isLockedOut(nowMs)) return false to current
        if (!pin.all { it.isDigit() }) return false to current

        // Enforce exact configured length when known; allow 4..6 only for pre-migration legacy PINs
        val expectedLength = current.pinLength
        if (expectedLength != null && pin.length != expectedLength) {
            return false to current
        }
        if (expectedLength == null && pin.length !in 4..6) {
            return false to current
        }

        val salt = prefs.getString(KEY_PIN_SALT, null)?.let(KeystoreEnvelope::decrypt) ?: return false to current
        val hash = prefs.getString(KEY_PIN_HASH, null)?.let(KeystoreEnvelope::decrypt) ?: return false to current
        val ok = CredentialVerifier.verifyPin(pin, salt, hash)
        if (ok) {
            prefs.edit().apply {
                // Safe one-time migration: record legacy PIN length only after cryptographic verification
                if (expectedLength == null && pin.length in 4..6) {
                    putInt(KEY_PIN_LENGTH, pin.length)
                }
                putInt(KEY_FAILED_ATTEMPTS, 0)
                putLong(KEY_LOCKED_UNTIL, 0L)
            }.commit()
        } else {
            val attempts = current.failedPinAttempts + 1
            val lockDuration = CredentialVerifier.computeLockoutDurationMs(attempts)
            prefs.edit()
                .putInt(KEY_FAILED_ATTEMPTS, attempts)
                .putLong(KEY_LOCKED_UNTIL, if (lockDuration > 0L) nowMs + lockDuration else 0L)
                .commit()
        }
        return ok to loadState()
    }

    fun setPattern(nodes: List<Int>): String? {
        CredentialVerifier.validateNewPattern(nodes)?.let { return it }
        val hashed = CredentialVerifier.hashPin(CredentialVerifier.encodePattern(nodes))
        prefs.edit()
            .putString(KEY_PAT_SALT, KeystoreEnvelope.encrypt(hashed.saltBase64))
            .putString(KEY_PAT_HASH, KeystoreEnvelope.encrypt(hashed.hashBase64))
            .commit()
        return null
    }

    fun verifyPattern(nodes: List<Int>, nowMs: Long = System.currentTimeMillis()): Pair<Boolean, SecuritySetupState> {
        val current = loadState()
        if (!current.patternConfigured) return false to current
        if (current.isLockedOut(nowMs)) return false to current
        val salt = prefs.getString(KEY_PAT_SALT, null)?.let(KeystoreEnvelope::decrypt) ?: return false to current
        val hash = prefs.getString(KEY_PAT_HASH, null)?.let(KeystoreEnvelope::decrypt) ?: return false to current
        val ok = CredentialVerifier.verifyPin(CredentialVerifier.encodePattern(nodes), salt, hash)
        if (ok) {
            prefs.edit().putInt(KEY_FAILED_ATTEMPTS, 0).putLong(KEY_LOCKED_UNTIL, 0L).commit()
        } else {
            val attempts = current.failedPinAttempts + 1
            val lockDuration = CredentialVerifier.computeLockoutDurationMs(attempts)
            prefs.edit()
                .putInt(KEY_FAILED_ATTEMPTS, attempts)
                .putLong(KEY_LOCKED_UNTIL, if (lockDuration > 0L) nowMs + lockDuration else 0L)
                .commit()
        }
        return ok to loadState()
    }

    fun clearPattern(): SecuritySetupState {
        prefs.edit()
            .remove(KEY_PAT_SALT)
            .remove(KEY_PAT_HASH)
            .commit()
        return loadState()
    }

    fun setBiometricEnabled(enabled: Boolean): SecuritySetupState {
        prefs.edit()
            .putBoolean(KEY_BIO_ENABLED, enabled)
            .apply { if (enabled) putBoolean(KEY_BIO_FALLBACK_ACK, false) }
            .commit()
        return loadState()
    }

    fun acknowledgeBiometricFallback(acknowledged: Boolean): SecuritySetupState {
        prefs.edit().putBoolean(KEY_BIO_FALLBACK_ACK, acknowledged).commit()
        return loadState()
    }

    fun resetSecurityCredentials(): SecuritySetupState {
        prefs.edit().clear().commit()
        return loadState()
    }

    companion object {
        const val SECURITY_PREFS_NAME = "attendx_security_private"
        private const val KEY_PIN_SALT = "pin_salt_enc"
        private const val KEY_PIN_HASH = "pin_hash_enc"
        private const val KEY_PIN_LENGTH = "pin_length"
        private const val KEY_PAT_SALT = "pat_salt_enc"
        private const val KEY_PAT_HASH = "pat_hash_enc"
        private const val KEY_BIO_ENABLED = "bio_enabled"
        private const val KEY_BIO_FALLBACK_ACK = "bio_fallback_ack"
        private const val KEY_FAILED_ATTEMPTS = "failed_attempts"
        private const val KEY_LOCKED_UNTIL = "locked_until_ms"
        private const val KEY_RECOVERY_FAILED_ATTEMPTS = "recovery_failed_attempts"
        private const val KEY_RECOVERY_LOCKED_UNTIL = "recovery_locked_until_ms"
        private const val KEY_PIN_UPDATED_AT = "pin_updated_at_ms"

        fun checkStrongBiometric(context: Context): BiometricHardwareStatus {
            return runCatching {
                val bm = BiometricManager.from(context)
                when (bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)) {
                    BiometricManager.BIOMETRIC_SUCCESS -> BiometricHardwareStatus.READY
                    BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricHardwareStatus.NOT_ENROLLED
                    BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE,
                    BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE,
                    BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED,
                    BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED -> BiometricHardwareStatus.UNSUPPORTED
                    else -> BiometricHardwareStatus.UNKNOWN
                }
            }.getOrElse { DeviceCapabilities.biometricStatus(context) }
        }

        fun biometricEnrollmentIntent(): Intent {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
                    putExtra(
                        Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,
                        BiometricManager.Authenticators.BIOMETRIC_STRONG
                    )
                }
            } else {
                Intent(Settings.ACTION_SECURITY_SETTINGS)
            }
        }

        fun launchBiometricPrompt(
            activity: FragmentActivity,
            title: String,
            subtitle: String,
            negativeButtonText: String = "Use PIN instead",
            onOutcome: (BiometricPromptOutcome) -> Unit
        ) {
            val executor = ContextCompat.getMainExecutor(activity)
            val prompt = BiometricPrompt(
                activity,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        onOutcome(BiometricPromptOutcome.Succeeded)
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        when (errorCode) {
                            BiometricPrompt.ERROR_USER_CANCELED,
                            BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                            BiometricPrompt.ERROR_CANCELED -> onOutcome(BiometricPromptOutcome.Cancelled)
                            BiometricPrompt.ERROR_LOCKOUT,
                            BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> onOutcome(BiometricPromptOutcome.Lockout(errString.toString()))
                            else -> onOutcome(BiometricPromptOutcome.Error(errString.toString()))
                        }
                    }

                    override fun onAuthenticationFailed() {
                        // BiometricPrompt stays open for retry; no terminal callback needed.
                    }
                }
            )
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setNegativeButtonText(negativeButtonText)
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                .build()
            prompt.authenticate(info)
        }
    }
}
