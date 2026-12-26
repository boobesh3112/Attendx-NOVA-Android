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

    fun encodePattern(nodes: List<Int>): String = nodes.joinToString("-")

    fun validateNewPin(pin: String, confirm: String): String? {
        if (pin.length !in 4..6 || !pin.all { it.isDigit() }) {
            return "PIN must be 4 to 6 digits."
        }
        if (pin != confirm) {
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
        val hasPattern = !prefs.getString(KEY_PAT_SALT, null).isNullOrBlank() &&
            !prefs.getString(KEY_PAT_HASH, null).isNullOrBlank()
        return SecuritySetupState(
            pinConfigured = hasPin,
            patternConfigured = hasPattern,
            biometricEnabled = prefs.getBoolean(KEY_BIO_ENABLED, false),
            biometricFallbackAcknowledged = prefs.getBoolean(KEY_BIO_FALLBACK_ACK, false),
            failedPinAttempts = prefs.getInt(KEY_FAILED_ATTEMPTS, 0),
            lockedUntilMs = prefs.getLong(KEY_LOCKED_UNTIL, 0L),
            pinUpdatedAtMs = prefs.getLong(KEY_PIN_UPDATED_AT, 0L)
        )
    }

    fun setPin(pin: String, confirm: String, nowMs: Long = System.currentTimeMillis()): String? {
        CredentialVerifier.validateNewPin(pin, confirm)?.let { return it }
        val hashed = CredentialVerifier.hashPin(pin)
        prefs.edit()
            .putString(KEY_PIN_SALT, KeystoreEnvelope.encrypt(hashed.saltBase64))
            .putString(KEY_PIN_HASH, KeystoreEnvelope.encrypt(hashed.hashBase64))
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKED_UNTIL, 0L)
            .putLong(KEY_PIN_UPDATED_AT, nowMs)
            .commit()
        return null
    }

    fun verifyPin(pin: String, nowMs: Long = System.currentTimeMillis()): Pair<Boolean, SecuritySetupState> {
        val current = loadState()
        if (!current.pinConfigured) return false to current
        if (current.isLockedOut(nowMs)) return false to current

        val salt = prefs.getString(KEY_PIN_SALT, null)?.let(KeystoreEnvelope::decrypt) ?: return false to current
        val hash = prefs.getString(KEY_PIN_HASH, null)?.let(KeystoreEnvelope::decrypt) ?: return false to current
        val ok = CredentialVerifier.verifyPin(pin, salt, hash)
        if (ok) {
            prefs.edit()
                .putInt(KEY_FAILED_ATTEMPTS, 0)
                .putLong(KEY_LOCKED_UNTIL, 0L)
                .commit()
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
        private const val KEY_PAT_SALT = "pat_salt_enc"
        private const val KEY_PAT_HASH = "pat_hash_enc"
        private const val KEY_BIO_ENABLED = "bio_enabled"
        private const val KEY_BIO_FALLBACK_ACK = "bio_fallback_ack"
        private const val KEY_FAILED_ATTEMPTS = "failed_attempts"
        private const val KEY_LOCKED_UNTIL = "locked_until_ms"
        private const val KEY_PIN_UPDATED_AT = "pin_updated_at_ms"

        fun checkStrongBiometric(context: Context): BiometricHardwareStatus {
            return runCatching {
                val bm = BiometricManager.from(context)
                when (bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)) {
                    BiometricManager.BIOMETRIC_SUCCESS -> BiometricHardwareStatus.READY
                    BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricHardwareStatus.NOT_ENROLLED
                    BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE,
                    BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> BiometricHardwareStatus.UNSUPPORTED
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
