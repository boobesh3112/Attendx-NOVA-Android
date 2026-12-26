package com.attendx.nova.model

/**
 * Top-level entry flow stages enforced before reaching the Dashboard.
 */
enum class AppEntryStage {
    INTRO,
    WELCOME,
    AUTH,
    MIGRATION_CONFIRM,
    ONBOARDING,
    POST_SETUP_INTRO,
    APP_LOCK,
    DASHBOARD
}

/**
 * Authentication mode for the current session.
 * Never claims cloud authentication when running in LOCAL_ONLY mode.
 */
enum class AuthMode(val label: String) {
    NONE("Not Signed In"),
    LOCAL_ONLY("Local-Only Workspace"),
    FIREBASE_EMAIL("Email Account (Firebase)"),
    GOOGLE_FIREBASE("Google Account (Firebase)"),
    PHONE_FIREBASE("Phone Account (Firebase)")
}

enum class AuthTab {
    SIGN_IN,
    SIGN_UP
}

data class AuthSession(
    val isAuthenticated: Boolean = false,
    val mode: AuthMode = AuthMode.NONE,
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val photoUrl: String = "",
    val rememberedDevice: Boolean = false,
    val signedInAtMs: Long = 0L
) {
    val isCloudAuthenticated: Boolean
        get() = isAuthenticated && (
            mode == AuthMode.FIREBASE_EMAIL ||
                mode == AuthMode.GOOGLE_FIREBASE ||
                mode == AuthMode.PHONE_FIREBASE
            )
}

data class AuthProviderConfigStatus(
    val firebaseConfigured: Boolean,
    val googleSignInConfigured: Boolean,
    val missingRequirements: List<String>
) {
    val anyCloudAuthReady: Boolean
        get() = firebaseConfigured
}

data class PasswordPolicyState(
    val lengthValid: Boolean,
    val hasUppercase: Boolean,
    val hasNumber: Boolean,
    val hasSpecial: Boolean,
    val matchesConfirmation: Boolean
) {
    val strengthScore: Int
        get() = listOf(lengthValid, hasUppercase, hasNumber, hasSpecial).count { it }

    val strengthLabel: String
        get() = when (strengthScore) {
            0 -> "Enter password"
            1 -> "Weak"
            2 -> "Fair"
            3 -> "Good"
            else -> "Strong"
        }

    val isReadyForSignUp: Boolean
        get() = lengthValid && hasUppercase && hasNumber && hasSpecial && matchesConfirmation
}

/**
 * Non-sensitive status snapshot of device security setup.
 * Contains ZERO PINs, patterns, salts, hashes, passwords, or biometric templates.
 */
data class SecuritySetupState(
    val pinConfigured: Boolean = false,
    val pinLength: Int? = null,
    val patternConfigured: Boolean = false,
    val biometricEnabled: Boolean = false,
    val biometricFallbackAcknowledged: Boolean = false,
    val failedPinAttempts: Int = 0,
    val lockedUntilMs: Long = 0L,
    val recoveryFailedAttempts: Int = 0,
    val recoveryLockedUntilMs: Long = 0L,
    val pinUpdatedAtMs: Long = 0L
) {
    /** True when the configured PIN's exact length (4, 6, or migrated legacy 5) is recorded. */
    val hasKnownPinLength: Boolean
        get() = pinLength != null && pinLength in 4..6

    /** True for pre-upgrade PINs whose hash exists without stored length metadata. */
    val isLegacyPinLengthUnknown: Boolean
        get() = pinConfigured && !hasKnownPinLength

    val pinLengthSummaryLabel: String
        get() = when (pinLength) {
            4 -> "4-digit"
            6 -> "6-digit"
            5 -> "Legacy 5-digit"
            else -> if (pinConfigured) "Legacy" else "Not set"
        }

    fun isLockedOut(nowMs: Long = System.currentTimeMillis()): Boolean =
        lockedUntilMs > nowMs

    fun lockoutRemainingSeconds(nowMs: Long = System.currentTimeMillis()): Int =
        if (lockedUntilMs > nowMs) (((lockedUntilMs - nowMs) + 999L) / 1000L).toInt() else 0

    fun isRecoveryLockedOut(nowMs: Long = System.currentTimeMillis()): Boolean =
        recoveryLockedUntilMs > nowMs

    fun recoveryLockoutRemainingSeconds(nowMs: Long = System.currentTimeMillis()): Int =
        if (recoveryLockedUntilMs > nowMs) (((recoveryLockedUntilMs - nowMs) + 999L) / 1000L).toInt() else 0

    fun isMandatoryRequirementSatisfied(biometricReadyOnDevice: Boolean): Boolean {
        if (!pinConfigured) return false
        return if (biometricReadyOnDevice) biometricEnabled || biometricFallbackAcknowledged else true
    }
}

enum class PinRecoveryMethod {
    GOOGLE_REAUTH,
    PHONE_SMS_REAUTH,
    NONE
}

data class PinRecoveryAvailability(
    val method: PinRecoveryMethod = PinRecoveryMethod.NONE,
    val title: String = "Recovery Unavailable",
    val description: String = "",
    val maskedTarget: String = ""
)

sealed interface PinRecoveryAuthResult {
    data class Verified(val method: PinRecoveryMethod) : PinRecoveryAuthResult
    data object Cancelled : PinRecoveryAuthResult
    data class Offline(val message: String = "You appear to be offline. Connect to the internet to verify your identity.") : PinRecoveryAuthResult
    data class SessionExpired(val message: String = "Your sign-in session has expired. Sign in again to verify your identity.") : PinRecoveryAuthResult
    data class Unavailable(val message: String) : PinRecoveryAuthResult
    data class Throttled(val message: String = "Too many failed verification attempts. Please wait and try again.") : PinRecoveryAuthResult
    data class Failed(val message: String) : PinRecoveryAuthResult
}

data class PinRecoveryUiState(
    val availability: PinRecoveryAvailability = PinRecoveryAvailability(),
    val isIdentityVerified: Boolean = false,
    val isBusy: Boolean = false,
    val codeSent: Boolean = false,
    val verificationId: String = "",
    val resendSecondsLeft: Int = 0,
    val errorMessage: String? = null,
    val infoMessage: String? = null
)

data class MfaFactorInfo(
    val uid: String,
    val phoneNumberMasked: String,
    val displayName: String = "SMS Verification",
    val enrollmentTimestampSec: Long = 0L
)

data class PhoneAuthUiState(
    val phoneNumber: String = "",
    val verificationId: String = "",
    val codeSent: Boolean = false,
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val resendSecondsLeft: Int = 0
)

data class PendingMfaChallengeState(
    val factors: List<MfaFactorInfo> = emptyList(),
    val selectedFactorIndex: Int = 0,
    val verificationId: String = "",
    val codeSent: Boolean = false,
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val resendSecondsLeft: Int = 0
)

data class MfaEnrollUiState(
    val phoneNumber: String = "",
    val verificationId: String = "",
    val codeSent: Boolean = false,
    val isBusy: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val resendSecondsLeft: Int = 0
)

sealed interface AuthResult {
    data class Success(val session: AuthSession) : AuthResult
    data object Cancelled : AuthResult
    data class Offline(val message: String = "You appear to be offline. Check your connection and try again.") : AuthResult
    data class NotConfigured(
        val message: String,
        val missingItems: List<String> = emptyList()
    ) : AuthResult
    data class AccountConflict(val message: String) : AuthResult
    data class MfaRequired(
        val factors: List<MfaFactorInfo>,
        val message: String = "Two-factor verification required. Enter the SMS code sent to your enrolled phone."
    ) : AuthResult
    data class Error(val message: String) : AuthResult
}

data class PasswordResetResult(
    val sent: Boolean,
    val message: String
)

data class LocalDataSummary(
    val studentsCount: Int = 0,
    val sessionsCount: Int = 0,
    val periodsCount: Int = 0,
    val facultyCount: Int = 0,
    val hasExistingData: Boolean = false
)
