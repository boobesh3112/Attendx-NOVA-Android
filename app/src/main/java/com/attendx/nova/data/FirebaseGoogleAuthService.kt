package com.attendx.nova.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.attendx.nova.R
import com.attendx.nova.model.AuthMode
import com.attendx.nova.model.AuthProviderConfigStatus
import com.attendx.nova.model.AuthResult
import com.attendx.nova.model.AuthSession
import com.attendx.nova.model.PasswordResetResult
import com.attendx.nova.model.PinRecoveryAuthResult
import com.attendx.nova.model.PinRecoveryMethod
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthMultiFactorException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.MultiFactorResolver
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

internal tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Firebase Authentication service backed by Jetpack Credential Manager Google Sign-In.
 *
 * Uses Google Sign-In (`GetSignInWithGoogleOption` for interactive sign-in, `GetGoogleIdOption`
 * for silent returning-user sign-in) exclusively. Email/Password auth is not provisioned by
 * default and requires manual enablement in Firebase Console.
 */
class FirebaseGoogleAuthService(
    private val appContext: Context,
    private val isOnlineProvider: () -> Boolean,
    private val onMfaChallenge: ((MultiFactorResolver) -> List<com.attendx.nova.model.MfaFactorInfo>)? = null
) : AuthService {

    companion object {
        private const val TAG = "Auth"
    }

    override fun configStatus(): AuthProviderConfigStatus = FirebaseConfigChecker.inspect(appContext)

    private fun resolveAuth(): FirebaseAuth? {
        return try {
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                FirebaseApp.initializeApp(appContext)
            }
            if (FirebaseApp.getApps(appContext).isNotEmpty()) {
                Firebase.auth
            } else {
                null
            }
        } catch (e: Exception) {
            Log.w(TAG, "FirebaseApp unavailable in current environment: ${e.message}")
            null
        }
    }

    private fun resolveWebClientId(context: Context): String {
        return runCatching { context.getString(R.string.default_web_client_id).trim() }
            .getOrDefault("")
    }

    /**
     * Reads the currently signed-in Firebase user (if FirebaseApp is initialized).
     */
    fun currentFirebaseSession(rememberedDevice: Boolean = true): AuthSession? {
        val user = resolveAuth()?.currentUser ?: return null
        return user.toAuthSession(rememberedDevice = rememberedDevice)
    }

    /**
     * Interactive Google Sign-In triggered by user tap.
     * Passes exactly one option (`GetSignInWithGoogleOption`) per `GetCredentialRequest`.
     */
    suspend fun signInWithGoogleInteractive(
        context: Context,
        isSignUp: Boolean
    ): AuthResult {
        if (!isOnlineProvider()) return AuthResult.Offline()

        val status = configStatus()
        if (!status.googleSignInConfigured) {
            val verb = if (isSignUp) "Google Sign-Up" else "Google Sign-In"
            return AuthResult.NotConfigured(
                message = "$verb requires a valid Firebase configuration and OAuth Web Client ID.",
                missingItems = status.missingRequirements
            )
        }

        val activity = context.findActivity()
            ?: return AuthResult.Error("Unable to open Google Sign-In right now. Please try again from the app screen.")

        val webClientId = resolveWebClientId(context)
        if (webClientId.isBlank()) {
            return AuthResult.NotConfigured(
                message = "Missing OAuth Web Client ID for Google Sign-In.",
                missingItems = status.missingRequirements
            )
        }

        val auth = resolveAuth()
            ?: return AuthResult.NotConfigured(
                message = "Firebase Authentication is not initialized on this device.",
                missingItems = status.missingRequirements
            )

        val option = GetSignInWithGoogleOption.Builder(serverClientId = webClientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()

        return executeCredentialRequest(
            activity = activity,
            request = request,
            auth = auth,
            isSilent = false
        )
    }

    /**
     * Optional silent startup sign-in for returning users who already authorized this app.
     * Passes exactly one option (`GetGoogleIdOption`) per `GetCredentialRequest`.
     */
    suspend fun attemptAutoSignIn(context: Context): AuthResult {
        if (!isOnlineProvider()) return AuthResult.Cancelled
        val status = configStatus()
        if (!status.googleSignInConfigured) return AuthResult.Cancelled

        val activity = context.findActivity() ?: return AuthResult.Cancelled
        val webClientId = resolveWebClientId(context)
        if (webClientId.isBlank()) return AuthResult.Cancelled

        val auth = resolveAuth() ?: return AuthResult.Cancelled
        val existingUser = auth.currentUser
        if (existingUser != null) {
            return AuthResult.Success(existingUser.toAuthSession(rememberedDevice = true))
        }

        val option = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setAutoSelectEnabled(true)
            .setServerClientId(webClientId)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()

        return executeCredentialRequest(
            activity = activity,
            request = request,
            auth = auth,
            isSilent = true
        )
    }

    private suspend fun executeCredentialRequest(
        activity: Activity,
        request: GetCredentialRequest,
        auth: FirebaseAuth,
        isSilent: Boolean
    ): AuthResult {
        val credentialManager = CredentialManager.create(activity)
        return try {
            val response = credentialManager.getCredential(activity, request)
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
                val authResult = auth.signInWithCredential(firebaseCredential).await()
                val user = authResult.user
                    ?: return AuthResult.Error("Google Sign-In succeeded but no user profile was returned.")
                AuthResult.Success(user.toAuthSession(rememberedDevice = true))
            } else {
                Log.w(TAG, "Unexpected credential type returned: ${credential.type}")
                if (isSilent) AuthResult.Cancelled
                else AuthResult.Error("Unsupported credential returned. Please choose a Google account.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            AuthResult.Cancelled
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No authorized Google credential available: ${e.message}")
            if (isSilent) {
                AuthResult.Cancelled
            } else {
                AuthResult.Error("No Google account found on this device. Add a Google account in Settings and try again.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GoogleIdTokenParsingException) {
            Log.e(TAG, "Failed to parse Google ID token", e)
            AuthResult.Error("Could not read your Google account token. Please try again.")
        } catch (e: FirebaseAuthMultiFactorException) {
            Log.i(TAG, "SMS MFA challenge required during Google Sign-In")
            val factors = onMfaChallenge?.invoke(e.resolver).orEmpty()
            AuthResult.MfaRequired(factors = factors)
        } catch (e: FirebaseAuthUserCollisionException) {
            Log.w(TAG, "Firebase account collision during Google Sign-In", e)
            AuthResult.AccountConflict("An account already exists with this email using a different sign-in method.")
        } catch (e: FirebaseNetworkException) {
            Log.w(TAG, "Network error during Google Sign-In", e)
            AuthResult.Offline()
        } catch (e: FirebaseAuthException) {
            Log.e(TAG, "Firebase Auth error (${e.errorCode}): ${e.message}", e)
            AuthResult.Error(friendlyFirebaseError(e))
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Credential Manager error: ${e.type} - ${e.message}", e)
            if (isSilent) {
                AuthResult.Cancelled
            } else {
                AuthResult.Error("Google Sign-In could not be completed (${e.message ?: "unknown error"}). Please try again.")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error during Google Sign-In", e)
            if (isSilent) {
                AuthResult.Cancelled
            } else {
                AuthResult.Error("Google Sign-In failed. Please try again.")
            }
        }
    }

    /**
     * Reauthenticates the currently signed-in Google Firebase user for local Forgot-PIN recovery.
     * Enforces matching UID, handles offline/expired/mismatch/cancelled states, and never logs tokens.
     */
    suspend fun reauthenticateGoogleForRecovery(
        context: Context,
        expectedUid: String
    ): PinRecoveryAuthResult {
        if (!isOnlineProvider()) return PinRecoveryAuthResult.Offline()
        val status = configStatus()
        if (!status.googleSignInConfigured) {
            return PinRecoveryAuthResult.Unavailable("Google verification is not available in this build.")
        }
        val activity = context.findActivity()
            ?: return PinRecoveryAuthResult.Unavailable("Unable to open Google verification right now.")
        val webClientId = resolveWebClientId(context)
        if (webClientId.isBlank()) {
            return PinRecoveryAuthResult.Unavailable("Google verification is not configured on this device.")
        }
        val auth = resolveAuth()
            ?: return PinRecoveryAuthResult.Unavailable("Authentication service is unavailable on this device.")
        val currentUser = auth.currentUser
            ?: return PinRecoveryAuthResult.SessionExpired("Your Google session expired. Sign in again to verify your identity.")
        if (expectedUid.isBlank() || currentUser.uid != expectedUid) {
            return PinRecoveryAuthResult.Failed("The active Google session does not match this workspace account.")
        }

        val option = GetSignInWithGoogleOption.Builder(serverClientId = webClientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()
        val credentialManager = CredentialManager.create(activity)
        return try {
            val response = credentialManager.getCredential(activity, request)
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
                val result = currentUser.reauthenticateAndRetrieveData(firebaseCred).await()
                if (result.user?.uid != expectedUid) {
                    PinRecoveryAuthResult.Failed("Choose the same Google account linked to this workspace.")
                } else {
                    PinRecoveryAuthResult.Verified(PinRecoveryMethod.GOOGLE_REAUTH)
                }
            } else {
                PinRecoveryAuthResult.Failed("Unsupported credential returned. Please choose your linked Google account.")
            }
        } catch (_: GetCredentialCancellationException) {
            PinRecoveryAuthResult.Cancelled
        } catch (_: NoCredentialException) {
            PinRecoveryAuthResult.Unavailable("No Google account found on this device.")
        } catch (e: CancellationException) {
            throw e
        } catch (_: GoogleIdTokenParsingException) {
            PinRecoveryAuthResult.Failed("Could not verify your Google account token. Please try again.")
        } catch (_: FirebaseTooManyRequestsException) {
            PinRecoveryAuthResult.Throttled()
        } catch (_: FirebaseNetworkException) {
            PinRecoveryAuthResult.Offline()
        } catch (e: FirebaseAuthInvalidUserException) {
            Log.w(TAG, "Recovery Google session invalid (${e.errorCode})")
            PinRecoveryAuthResult.SessionExpired("Your Google session expired. Sign in again to verify your identity.")
        } catch (e: FirebaseAuthException) {
            Log.w(TAG, "Recovery Google reauth error (${e.errorCode})")
            when (e.errorCode) {
                "ERROR_USER_MISMATCH" ->
                    PinRecoveryAuthResult.Failed("Choose the same Google account linked to this workspace.")
                "ERROR_USER_TOKEN_EXPIRED", "ERROR_INVALID_USER_TOKEN" ->
                    PinRecoveryAuthResult.SessionExpired("Your Google session expired. Sign in again to verify your identity.")
                "ERROR_TOO_MANY_REQUESTS" ->
                    PinRecoveryAuthResult.Throttled()
                else ->
                    PinRecoveryAuthResult.Failed(friendlyFirebaseError(e))
            }
        } catch (e: GetCredentialException) {
            Log.w(TAG, "Recovery Credential Manager error (${e.type})")
            PinRecoveryAuthResult.Failed("Google verification could not be completed. Please try again.")
        } catch (_: Exception) {
            PinRecoveryAuthResult.Failed("Google verification failed. Please try again.")
        }
    }

    private fun friendlyFirebaseError(e: FirebaseAuthException): String {
        return when (e.errorCode) {
            "ERROR_INVALID_CREDENTIAL" -> "Google credentials were invalid or expired. Please try again."
            "ERROR_USER_DISABLED" -> "This account has been disabled."
            "ERROR_OPERATION_NOT_ALLOWED" -> "Google Sign-In is not enabled in Firebase Console for this project."
            "ERROR_TOO_MANY_REQUESTS" -> "Too many sign-in attempts. Please wait a moment and try again."
            else -> e.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "Authentication failed. Please try again."
        }
    }

    private fun FirebaseUser.toAuthSession(rememberedDevice: Boolean): AuthSession {
        val hasGoogle = providerData.any { it.providerId == "google.com" }
        val mode = when {
            hasGoogle -> AuthMode.GOOGLE_FIREBASE
            !phoneNumber.isNullOrBlank() -> AuthMode.PHONE_FIREBASE
            else -> AuthMode.GOOGLE_FIREBASE
        }
        return AuthSession(
            isAuthenticated = true,
            mode = mode,
            userId = uid,
            displayName = displayName?.trim().orEmpty(),
            email = email?.trim().orEmpty(),
            phoneNumber = phoneNumber?.trim().orEmpty(),
            photoUrl = photoUrl?.toString().orEmpty(),
            rememberedDevice = rememberedDevice,
            signedInAtMs = System.currentTimeMillis()
        )
    }

    override suspend fun signInWithEmail(
        email: String,
        password: String,
        rememberDevice: Boolean
    ): AuthResult {
        val emailError = ProfileValidation.validateEmail(email, required = true)
        if (emailError != null) return AuthResult.Error(emailError)
        if (password.isBlank()) return AuthResult.Error("Password is required.")
        if (!isOnlineProvider()) return AuthResult.Offline()
        Log.w(
            TAG,
            "Email/Password sign-in unavailable in project=${resolveProjectId()}; provider is not enabled/wired in this build."
        )
        return AuthResult.NotConfigured(
            message = "Email sign-in isn't available right now. Please sign in with Google or Phone (SMS).",
            missingItems = emptyList()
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
        Log.w(
            TAG,
            "Email/Password registration unavailable in project=${resolveProjectId()}; provider is not enabled/wired in this build."
        )
        return AuthResult.NotConfigured(
            message = "Email sign-up isn't available right now. Please continue with Google or Phone (SMS).",
            missingItems = emptyList()
        )
    }

    override suspend fun signInWithGoogle(isSignUp: Boolean): AuthResult {
        return AuthResult.Error("Google Sign-In requires an Activity context. Please tap the Google Sign-In button.")
    }

    override suspend fun sendPasswordReset(email: String): PasswordResetResult {
        val emailError = ProfileValidation.validateEmail(email, required = true)
        if (emailError != null) {
            return PasswordResetResult(false, emailError)
        }
        if (!isOnlineProvider()) {
            return PasswordResetResult(false, "You appear to be offline. Connect to the internet to request a password reset.")
        }
        Log.w(
            TAG,
            "Password reset requested but Email/Password provider is unavailable in project=${resolveProjectId()}."
        )
        return PasswordResetResult(
            sent = false,
            message = "Password reset isn't available right now. Please sign in with Google or Phone (SMS)."
        )
    }

    private fun resolveProjectId(): String =
        runCatching { appContext.getString(com.attendx.nova.R.string.project_id) }
            .getOrDefault("unknown")

    override suspend fun signOut() {
        signOutWithCredentialManager(appContext)
    }

    suspend fun signOutWithCredentialManager(context: Context) {
        withContext(NonCancellable) {
            try {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear Credential Manager state on sign-out: ${e.message}")
            } finally {
                try {
                    resolveAuth()?.signOut()
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to sign out of Firebase Auth: ${e.message}")
                }
            }
        }
    }
}
