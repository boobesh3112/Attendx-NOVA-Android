package com.attendx.nova.data

import android.content.Context
import com.attendx.nova.R
import com.attendx.nova.model.AuthProviderConfigStatus
import com.attendx.nova.model.AuthResult
import com.attendx.nova.model.AuthSession
import com.attendx.nova.model.ClassProfile
import com.attendx.nova.model.PasswordPolicyState
import com.attendx.nova.model.PasswordResetResult

/**
 * Provider-backed authentication contract.
 * Never stores plaintext passwords locally or fakes cloud auth success when unconfigured.
 */
interface AuthService {
    fun configStatus(): AuthProviderConfigStatus
    suspend fun signInWithEmail(
        email: String,
        password: String,
        rememberDevice: Boolean
    ): AuthResult

    suspend fun signUpWithEmail(
        fullName: String,
        email: String,
        password: String
    ): AuthResult

    suspend fun signInWithGoogle(isSignUp: Boolean): AuthResult
    suspend fun sendPasswordReset(email: String): PasswordResetResult
    suspend fun signOut()
}

/**
 * Live password-policy validator matching the Create Account reference requirements:
 * 8–16 characters, 1 uppercase letter, 1 number, 1 special symbol, and confirmation match.
 */
object PasswordPolicyValidator {
    const val MIN_LENGTH = 8
    const val MAX_LENGTH = 16

    fun evaluate(password: String, confirmation: String = ""): PasswordPolicyState {
        return PasswordPolicyState(
            lengthValid = password.length in MIN_LENGTH..MAX_LENGTH,
            hasUppercase = password.any { it.isUpperCase() },
            hasNumber = password.any { it.isDigit() },
            hasSpecial = password.any { !it.isLetterOrDigit() && !it.isWhitespace() },
            matchesConfirmation = password.isNotEmpty() && password == confirmation
        )
    }
}

/**
 * UI visibility & validation state for the Create Account password strength meter,
 * requirements panel, confirmation-match row, and inline field errors.
 */
data class SignUpPasswordFeedbackState(
    val policy: PasswordPolicyState,
    val showStrengthMeter: Boolean,
    val showRequirementsPanel: Boolean,
    val showMatchRow: Boolean,
    val passwordError: String?,
    val confirmError: String?
)

object SignUpPasswordFeedbackPolicy {
    fun evaluate(
        password: String,
        confirmation: String,
        submitted: Boolean
    ): SignUpPasswordFeedbackState {
        val policy = PasswordPolicyValidator.evaluate(password, confirmation)
        val hasPassword = password.isNotEmpty()
        val hasConfirmation = confirmation.isNotEmpty()
        val coreValid = policy.lengthValid && policy.hasUppercase && policy.hasNumber && policy.hasSpecial
        val passwordError = when {
            password.length > PasswordPolicyValidator.MAX_LENGTH ->
                "Maximum ${PasswordPolicyValidator.MAX_LENGTH} characters allowed."
            submitted && !hasPassword ->
                "Password is required (8–16 characters, uppercase, number, symbol)."
            submitted && !coreValid ->
                "Meet all password requirements below."
            else -> null
        }
        val confirmError = when {
            hasConfirmation && !policy.matchesConfirmation ->
                "Passwords do not match."
            submitted && !hasConfirmation ->
                "Please confirm your password."
            else -> null
        }
        return SignUpPasswordFeedbackState(
            policy = policy,
            showStrengthMeter = hasPassword,
            showRequirementsPanel = hasPassword,
            showMatchRow = hasPassword && hasConfirmation,
            passwordError = passwordError,
            confirmError = confirmError
        )
    }
}

/**
 * Checks whether Firebase Authentication & Google Sign-In resources are present in the APK.
 * Contains zero hardcoded API keys, project IDs, or OAuth client secrets.
 */
object FirebaseConfigChecker {
    fun inspect(context: Context): AuthProviderConfigStatus {
        fun hasStringResource(resId: Int): Boolean {
            return runCatching { context.getString(resId).isNotBlank() }.getOrDefault(false)
        }

        val hasGoogleAppId = hasStringResource(R.string.google_app_id)
        val hasProjectId = hasStringResource(R.string.project_id)
        val hasApiKey = hasStringResource(R.string.google_api_key)
        val hasWebClientId = hasStringResource(R.string.default_web_client_id)

        val firebaseReady = hasGoogleAppId && hasProjectId && hasApiKey
        val googleReady = firebaseReady && hasWebClientId

        val missing = buildList {
            if (!hasGoogleAppId || !hasProjectId || !hasApiKey) {
                add("app/google-services.json with the Google Services Gradle plugin")
            }
            if (!hasWebClientId) {
                add("OAuth 2.0 Web Client ID (default_web_client_id) from Firebase Console")
            }
            if (!firebaseReady) {
                add("Firebase Authentication Google provider enabled")
                add("Android SHA-1 and SHA-256 signing certificate fingerprints registered in Firebase")
            }
        }
        return AuthProviderConfigStatus(
            firebaseConfigured = firebaseReady,
            googleSignInConfigured = googleReady,
            missingRequirements = missing
        )
    }
}

/**
 * Applies authenticated name/email/photo values only when the target field is blank or still
 * holds the default placeholder, so user edits are never silently overwritten.
 */
object AuthProfilePrefillHelper {
    private const val DEFAULT_REP_NAME = "Class Representative"

    fun mergeIntoProfile(
        existing: ClassProfile,
        session: AuthSession
    ): ClassProfile {
        val incomingName = session.displayName.trim()
        val incomingEmail = session.email.trim()
        val incomingPhone = session.phoneNumber.trim()
        val shouldUseName = incomingName.isNotBlank() &&
            (existing.repName.isBlank() || existing.repName == DEFAULT_REP_NAME)
        val shouldUseEmail = incomingEmail.isNotBlank() && existing.repEmail.isBlank()
        val shouldUsePhone = incomingPhone.isNotBlank() && existing.phone.isBlank()
        return existing.copy(
            repName = if (shouldUseName) incomingName else existing.repName,
            repEmail = if (shouldUseEmail) incomingEmail else existing.repEmail,
            phone = if (shouldUsePhone) incomingPhone else existing.phone
        )
    }

    fun firstNameOrFallback(name: String, fallback: String = "Class Rep"): String {
        val cleaned = name.trim()
        if (cleaned.isBlank() || cleaned == DEFAULT_REP_NAME) return fallback
        return cleaned.substringBefore(" ").ifBlank { fallback }
    }
}

/**
 * Default adapter used until Firebase Authentication (`google-services.json` + OAuth client ID)
 * is provisioned and approved. Strictly validates inputs and connectivity, and NEVER fakes
 * authentication success or stores passwords locally.
 */
class UnavailableFirebaseAuthService(
    private val configStatusProvider: () -> AuthProviderConfigStatus,
    private val isOnlineProvider: () -> Boolean
) : AuthService {

    override fun configStatus(): AuthProviderConfigStatus = configStatusProvider()

    override suspend fun signInWithEmail(
        email: String,
        password: String,
        rememberDevice: Boolean
    ): AuthResult {
        val emailError = ProfileValidation.validateEmail(email, required = true)
        if (emailError != null) return AuthResult.Error(emailError)
        if (password.isBlank()) return AuthResult.Error("Password is required.")
        if (!isOnlineProvider()) return AuthResult.Offline()
        val cfg = configStatusProvider()
        return AuthResult.NotConfigured(
            message = "Email sign-in isn't available right now. Please try another sign-in option.",
            missingItems = cfg.missingRequirements
        )
    }

    override suspend fun signUpWithEmail(
        fullName: String,
        email: String,
        password: String
    ): AuthResult {
        if (fullName.trim().length < 2) return AuthResult.Error("Enter your full name.")
        val emailError = ProfileValidation.validateEmail(email, required = true)
        if (emailError != null) return AuthResult.Error(emailError)
        val policy = PasswordPolicyValidator.evaluate(password, password)
        if (!policy.isReadyForSignUp) {
            return AuthResult.Error("Password must be 8–16 characters with an uppercase letter, number, and special symbol.")
        }
        if (!isOnlineProvider()) return AuthResult.Offline()
        val cfg = configStatusProvider()
        return AuthResult.NotConfigured(
            message = "Email sign-up isn't available right now. No password was saved.",
            missingItems = cfg.missingRequirements
        )
    }

    override suspend fun signInWithGoogle(isSignUp: Boolean): AuthResult {
        if (!isOnlineProvider()) return AuthResult.Offline()
        val cfg = configStatusProvider()
        val verb = if (isSignUp) "Google Sign-Up" else "Google Sign-In"
        return AuthResult.NotConfigured(
            message = "$verb isn't available right now. Please try again later.",
            missingItems = cfg.missingRequirements
        )
    }

    override suspend fun sendPasswordReset(email: String): PasswordResetResult {
        val emailError = ProfileValidation.validateEmail(email, required = true)
        if (emailError != null) {
            return PasswordResetResult(false, emailError)
        }
        if (!isOnlineProvider()) {
            return PasswordResetResult(false, "You appear to be offline. Connect to the internet to request a password reset.")
        }
        return PasswordResetResult(
            sent = false,
            message = "Password reset isn't available right now. No reset email was sent."
        )
    }

    override suspend fun signOut() {
        // No remote session to revoke until cloud sign-in is active.
    }
}
