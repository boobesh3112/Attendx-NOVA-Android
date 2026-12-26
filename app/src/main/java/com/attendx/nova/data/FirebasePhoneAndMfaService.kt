package com.attendx.nova.data

import android.content.Context
import android.util.Log
import com.attendx.nova.model.AuthMode
import com.attendx.nova.model.AuthResult
import com.attendx.nova.model.AuthSession
import com.attendx.nova.model.MfaFactorInfo
import com.attendx.nova.model.PinRecoveryAuthResult
import com.attendx.nova.model.PinRecoveryMethod
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthMultiFactorException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.MultiFactorResolver
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.PhoneMultiFactorGenerator
import com.google.firebase.auth.PhoneMultiFactorInfo
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

/**
 * Callback events emitted by Firebase Phone Auth & SMS MFA code dispatch.
 */
sealed interface SmsCodeDispatchEvent {
    data class CodeSent(val verificationId: String) : SmsCodeDispatchEvent
    data class AutoVerified(val result: AuthResult) : SmsCodeDispatchEvent
    data class Failed(val message: String) : SmsCodeDispatchEvent
}

sealed interface MfaActionResult {
    data class Success(val message: String, val factors: List<MfaFactorInfo>) : MfaActionResult
    data class RecentLoginRequired(val message: String) : MfaActionResult
    data class Error(val message: String) : MfaActionResult
}

/**
 * Firebase Phone Provider authentication and SMS Multi-Factor Authentication (MFA) service.
 *
 * Security notes:
 * - Never persists `MultiFactorResolver`, resending tokens, verification IDs, or OTP codes to disk.
 * - Never logs raw phone numbers, verification IDs, or SMS codes.
 * - Uses Android Activity unwrapping via `findActivity()` and re-throws coroutine cancellation.
 */
class FirebasePhoneAndMfaService(
    private val appContext: Context,
    private val isOnlineProvider: () -> Boolean
) {

    companion object {
        private const val TAG = "PhoneMfaAuth"
        private const val SMS_TIMEOUT_SECONDS = 60L

        internal fun describeOperationNotAllowed(rawMessage: String?, projectId: String?): String {
            val raw = rawMessage.orEmpty()
            val projSuffix = projectId?.takeIf { it.isNotBlank() }?.let { " (project: $it)" }.orEmpty()
            return when {
                raw.contains("region", ignoreCase = true) ->
                    "SMS sending to this country code is blocked$projSuffix. Enable it in Firebase Console → Authentication → Settings → SMS region policy."
                raw.contains("multi-factor", ignoreCase = true) || raw.contains("second factor", ignoreCase = true) ->
                    "SMS Multi-Factor Authentication is not enabled$projSuffix. Turn it on in Firebase Console → Authentication → Settings → Multi-factor authentication."
                else ->
                    "Phone Authentication is disabled for this app's Firebase project$projSuffix. Enable Phone in Authentication → Sign-in method and allow your country code in SMS region policy."
            }
        }

        internal fun describePhoneServerError(rawMessage: String?, projectId: String?): String? {
            val raw = rawMessage.orEmpty()
            val projSuffix = projectId?.takeIf { it.isNotBlank() }?.let { " (project: $it)" }.orEmpty()
            return when {
                raw.contains("17006") || raw.contains("until this region", ignoreCase = true) ->
                    describeOperationNotAllowed(raw, projectId)
                raw.contains("17499") || raw.contains("BILLING_NOT_ENABLED", ignoreCase = true) ->
                    "Real SMS sign-in requires Firebase Blaze (pay-as-you-go) billing$projSuffix. Upgrade billing in Firebase Console, or use a test phone number under Authentication → Sign-in method → Phone for free testing."
                raw.contains("17042") || raw.contains("TOO_SHORT", ignoreCase = true) ->
                    "That phone number is too short for the selected country code. Enter the full number (e.g., +919876543210)."
                raw.contains("TOO_LONG", ignoreCase = true) ->
                    "That phone number is too long for the selected country code. Please double-check the digits."
                else -> null
            }
        }
    }

    // Held strictly in memory for the active challenge/flow; cleared on cancel, sign-out, or completion.
    @Volatile
    private var pendingResolver: MultiFactorResolver? = null

    @Volatile
    private var phoneResendToken: PhoneAuthProvider.ForceResendingToken? = null

    @Volatile
    private var mfaChallengeResendToken: PhoneAuthProvider.ForceResendingToken? = null

    @Volatile
    private var mfaEnrollResendToken: PhoneAuthProvider.ForceResendingToken? = null

    @Volatile
    private var recoveryResendToken: PhoneAuthProvider.ForceResendingToken? = null

    private fun resolveAuth(): FirebaseAuth? {
        return try {
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                FirebaseApp.initializeApp(appContext)
            }
            if (FirebaseApp.getApps(appContext).isNotEmpty()) Firebase.auth else null
        } catch (e: Exception) {
            Log.w(TAG, "FirebaseApp unavailable: ${e.message}")
            null
        }
    }

    /**
     * Captures a live `MultiFactorResolver` returned from Google Sign-In or Phone Sign-In
     * and converts its enrolled hints into display-safe masked models.
     */
    fun captureMfaResolver(resolver: MultiFactorResolver): List<MfaFactorInfo> {
        pendingResolver = resolver
        mfaChallengeResendToken = null
        return resolver.hints.mapNotNull { hint ->
            val phoneHint = hint as? PhoneMultiFactorInfo ?: return@mapNotNull null
            MfaFactorInfo(
                uid = phoneHint.uid,
                phoneNumberMasked = ProfileValidation.maskPhoneNumber(phoneHint.phoneNumber),
                displayName = phoneHint.displayName?.takeIf { it.isNotBlank() } ?: "SMS Verification",
                enrollmentTimestampSec = phoneHint.enrollmentTimestamp
            )
        }
    }

    fun clearPendingMfaChallenge() {
        pendingResolver = null
        mfaChallengeResendToken = null
    }

    fun clearTransientTokens() {
        phoneResendToken = null
        mfaChallengeResendToken = null
        mfaEnrollResendToken = null
        recoveryResendToken = null
        pendingResolver = null
    }

    /** Sends an SMS OTP for primary Phone Number Sign-In. */
    fun sendPhoneVerificationCode(
        context: Context,
        e164Phone: String,
        isResend: Boolean,
        onEvent: (SmsCodeDispatchEvent) -> Unit,
        onAutoVerifiedCredential: (PhoneAuthCredential) -> Unit
    ) {
        val phoneErr = ProfileValidation.validateE164Phone(e164Phone)
        if (phoneErr != null) {
            onEvent(SmsCodeDispatchEvent.Failed(phoneErr))
            return
        }
        if (!isOnlineProvider()) {
            onEvent(SmsCodeDispatchEvent.Failed("You appear to be offline. Connect to the internet to receive an SMS code."))
            return
        }
        val activity = context.findActivity()
        if (activity == null) {
            onEvent(SmsCodeDispatchEvent.Failed("Unable to launch phone verification right now. Please try again from the app screen."))
            return
        }
        val auth = resolveAuth()
        if (auth == null) {
            onEvent(SmsCodeDispatchEvent.Failed("Firebase Authentication is not configured on this device."))
            return
        }

        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                onAutoVerifiedCredential(credential)
            }

            override fun onVerificationFailed(e: FirebaseException) {
                Log.w(TAG, "Phone verification failed: ${e::class.java.simpleName} (${e.message})")
                onEvent(SmsCodeDispatchEvent.Failed(friendlyPhoneError(e)))
            }

            override fun onCodeSent(
                verificationId: String,
                token: PhoneAuthProvider.ForceResendingToken
            ) {
                phoneResendToken = token
                onEvent(SmsCodeDispatchEvent.CodeSent(verificationId))
            }

            override fun onCodeAutoRetrievalTimeOut(verificationId: String) {
                Log.i(TAG, "SMS auto-retrieval timed out; manual 6-digit code entry remains available.")
            }
        }

        val builder = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber(e164Phone.trim())
            .setTimeout(SMS_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)

        if (isResend) {
            phoneResendToken?.let { builder.setForceResendingToken(it) }
        }
        PhoneAuthProvider.verifyPhoneNumber(builder.build())
    }

    /** Completes primary Phone Sign-In from a user-entered 6-digit OTP code. */
    suspend fun verifyPhoneSmsCode(verificationId: String, smsCode: String): AuthResult {
        val codeErr = ProfileValidation.validateOtpCode(smsCode)
        if (codeErr != null) return AuthResult.Error(codeErr)
        if (verificationId.isBlank()) return AuthResult.Error("Request an SMS verification code first.")
        val credential = PhoneAuthProvider.getCredential(verificationId, smsCode.trim())
        return signInWithPhoneCredential(credential)
    }

    /** Signs in using a Firebase `PhoneAuthCredential` (manual OTP or instant auto-verify). */
    suspend fun signInWithPhoneCredential(credential: PhoneAuthCredential): AuthResult {
        if (!isOnlineProvider()) return AuthResult.Offline()
        val auth = resolveAuth()
            ?: return AuthResult.NotConfigured("Firebase Authentication is not initialized on this device.")
        return try {
            val result = auth.signInWithCredential(credential).await()
            val user = result.user
                ?: return AuthResult.Error("Phone sign-in succeeded but no user profile was returned.")
            phoneResendToken = null
            AuthResult.Success(user.toPhoneOrGoogleSession(rememberedDevice = true))
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthMultiFactorException) {
            val factors = captureMfaResolver(e.resolver)
            AuthResult.MfaRequired(factors = factors)
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            AuthResult.Error("Invalid or expired SMS code. Please check the code and try again.")
        } catch (e: FirebaseAuthUserCollisionException) {
            AuthResult.AccountConflict("An account already exists with these credentials using another sign-in method.")
        } catch (e: FirebaseNetworkException) {
            AuthResult.Offline()
        } catch (e: FirebaseAuthException) {
            Log.e(TAG, "Phone sign-in error (${e.errorCode}): ${e.message}")
            AuthResult.Error(friendlyPhoneError(e))
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected phone sign-in error", e)
            AuthResult.Error("Phone sign-in failed. Please try again.")
        }
    }

    /** Sends an SMS OTP for resolving a pending second-factor sign-in challenge. */
    fun sendMfaChallengeCode(
        context: Context,
        factorIndex: Int,
        isResend: Boolean,
        onEvent: (SmsCodeDispatchEvent) -> Unit
    ) {
        val resolver = pendingResolver
        if (resolver == null) {
            onEvent(SmsCodeDispatchEvent.Failed("Verification session expired. Please sign in again."))
            return
        }
        if (!isOnlineProvider()) {
            onEvent(SmsCodeDispatchEvent.Failed("You appear to be offline. Connect to the internet to receive the 2FA code."))
            return
        }
        val activity = context.findActivity()
        if (activity == null) {
            onEvent(SmsCodeDispatchEvent.Failed("Unable to send 2FA SMS right now. Please try again from the app screen."))
            return
        }
        val auth = resolveAuth()
        if (auth == null) {
            onEvent(SmsCodeDispatchEvent.Failed("Firebase Authentication is not initialized on this device."))
            return
        }
        val phoneHints = resolver.hints.filterIsInstance<PhoneMultiFactorInfo>()
        val selectedHint = phoneHints.getOrNull(factorIndex) ?: phoneHints.firstOrNull()
        if (selectedHint == null) {
            onEvent(SmsCodeDispatchEvent.Failed("No SMS second factor is available for this account."))
            return
        }

        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                // Keep manual resolve flow deterministic inside dialog by surfacing auto-verification not needed
                Log.i(TAG, "MFA SMS auto-verification callback received.")
            }

            override fun onVerificationFailed(e: FirebaseException) {
                Log.w(TAG, "MFA challenge SMS failed: ${e::class.java.simpleName} (${e.message})")
                onEvent(SmsCodeDispatchEvent.Failed(friendlyPhoneError(e)))
            }

            override fun onCodeSent(
                verificationId: String,
                token: PhoneAuthProvider.ForceResendingToken
            ) {
                mfaChallengeResendToken = token
                onEvent(SmsCodeDispatchEvent.CodeSent(verificationId))
            }
        }

        val builder = PhoneAuthOptions.newBuilder(auth)
            .setMultiFactorHint(selectedHint)
            .setMultiFactorSession(resolver.session)
            .setTimeout(SMS_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)

        if (isResend) {
            mfaChallengeResendToken?.let { builder.setForceResendingToken(it) }
        }
        PhoneAuthProvider.verifyPhoneNumber(builder.build())
    }

    /** Resolves a pending SMS MFA sign-in challenge using the entered 6-digit OTP code. */
    suspend fun resolveMfaChallenge(verificationId: String, smsCode: String): AuthResult {
        val resolver = pendingResolver
            ?: return AuthResult.Error("Two-factor challenge expired. Please sign in again.")
        val codeErr = ProfileValidation.validateOtpCode(smsCode)
        if (codeErr != null) return AuthResult.Error(codeErr)
        if (verificationId.isBlank()) return AuthResult.Error("Send an SMS verification code first.")
        if (!isOnlineProvider()) return AuthResult.Offline()

        return try {
            val credential = PhoneAuthProvider.getCredential(verificationId, smsCode.trim())
            val assertion = PhoneMultiFactorGenerator.getAssertion(credential)
            val result = resolver.resolveSignIn(assertion).await()
            val user = result.user
                ?: return AuthResult.Error("2FA verification succeeded, but no user profile was returned.")
            clearPendingMfaChallenge()
            AuthResult.Success(user.toPhoneOrGoogleSession(rememberedDevice = true))
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            AuthResult.Error("Incorrect or expired SMS verification code.")
        } catch (e: FirebaseNetworkException) {
            AuthResult.Offline()
        } catch (e: FirebaseAuthException) {
            Log.e(TAG, "MFA resolve failed (${e.errorCode}): ${e.message}")
            AuthResult.Error(friendlyPhoneError(e))
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected MFA resolve error", e)
            AuthResult.Error("Could not complete two-factor verification. Please try again.")
        }
    }

    /** Returns live enrolled SMS MFA factors for the currently signed-in Firebase user. */
    fun getEnrolledSmsFactors(): List<MfaFactorInfo> {
        val user = resolveAuth()?.currentUser ?: return emptyList()
        return user.extractSmsFactors()
    }

    fun isFirebaseUserSignedIn(): Boolean = resolveAuth()?.currentUser != null

    /** Sends an SMS OTP to enroll a new SMS second factor for the current Firebase user. */
    suspend fun sendMfaEnrollmentCode(
        context: Context,
        e164Phone: String,
        isResend: Boolean,
        onEvent: (SmsCodeDispatchEvent) -> Unit
    ) {
        val phoneErr = ProfileValidation.validateE164Phone(e164Phone)
        if (phoneErr != null) {
            onEvent(SmsCodeDispatchEvent.Failed(phoneErr))
            return
        }
        if (!isOnlineProvider()) {
            onEvent(SmsCodeDispatchEvent.Failed("You appear to be offline. Connect to the internet to enroll SMS 2FA."))
            return
        }
        val activity = context.findActivity()
        if (activity == null) {
            onEvent(SmsCodeDispatchEvent.Failed("Unable to start SMS 2FA enrollment right now."))
            return
        }
        val user = resolveAuth()?.currentUser
        if (user == null) {
            onEvent(SmsCodeDispatchEvent.Failed("Sign in with Google or Phone first to enable SMS two-factor authentication."))
            return
        }

        try {
            val session = user.multiFactor.session.await()
            val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                    Log.i(TAG, "MFA enrollment auto-verification received.")
                }

                override fun onVerificationFailed(e: FirebaseException) {
                    Log.w(TAG, "MFA enroll SMS failed: ${e::class.java.simpleName} (${e.message})")
                    onEvent(SmsCodeDispatchEvent.Failed(friendlyPhoneError(e)))
                }

                override fun onCodeSent(
                    verificationId: String,
                    token: PhoneAuthProvider.ForceResendingToken
                ) {
                    mfaEnrollResendToken = token
                    onEvent(SmsCodeDispatchEvent.CodeSent(verificationId))
                }
            }

            val builder = PhoneAuthOptions.newBuilder(resolveAuth()!!)
                .setPhoneNumber(e164Phone.trim())
                .setTimeout(SMS_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .setActivity(activity)
                .setCallbacks(callbacks)
                .setMultiFactorSession(session)

            if (isResend) {
                mfaEnrollResendToken?.let { builder.setForceResendingToken(it) }
            }
            PhoneAuthProvider.verifyPhoneNumber(builder.build())
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthRecentLoginRequiredException) {
            onEvent(SmsCodeDispatchEvent.Failed("For security, sign out and sign back in before enabling SMS 2FA."))
        } catch (e: FirebaseNetworkException) {
            onEvent(SmsCodeDispatchEvent.Failed("Network error. Check your connection and try again."))
        } catch (e: FirebaseException) {
            onEvent(SmsCodeDispatchEvent.Failed(friendlyPhoneError(e)))
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected MFA enrollment session error", e)
            onEvent(SmsCodeDispatchEvent.Failed("Could not start SMS 2FA enrollment. Please try again."))
        }
    }

    /** Completes SMS MFA enrollment using the verified OTP code. */
    suspend fun completeMfaEnrollment(
        verificationId: String,
        smsCode: String,
        displayName: String = "Primary Phone"
    ): MfaActionResult {
        val codeErr = ProfileValidation.validateOtpCode(smsCode)
        if (codeErr != null) return MfaActionResult.Error(codeErr)
        if (verificationId.isBlank()) return MfaActionResult.Error("Request an SMS verification code first.")
        if (!isOnlineProvider()) return MfaActionResult.Error("You appear to be offline.")
        val user = resolveAuth()?.currentUser
            ?: return MfaActionResult.Error("Sign in with Google or Phone first to enable SMS 2FA.")

        return try {
            val credential = PhoneAuthProvider.getCredential(verificationId, smsCode.trim())
            val assertion = PhoneMultiFactorGenerator.getAssertion(credential)
            val safeLabel = displayName.trim().ifBlank { "SMS Verification" }.take(32)
            user.multiFactor.enroll(assertion, safeLabel).await()
            mfaEnrollResendToken = null
            MfaActionResult.Success(
                message = "SMS two-factor authentication enabled.",
                factors = user.extractSmsFactors()
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthRecentLoginRequiredException) {
            MfaActionResult.RecentLoginRequired("Please sign out and sign back in recently before enrolling SMS 2FA.")
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            MfaActionResult.Error("Invalid or expired SMS code. Please try again.")
        } catch (e: FirebaseNetworkException) {
            MfaActionResult.Error("You appear to be offline. Connect and try again.")
        } catch (e: FirebaseAuthException) {
            MfaActionResult.Error(friendlyPhoneError(e))
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected MFA enroll error", e)
            MfaActionResult.Error("Could not enable SMS 2FA. Please try again.")
        }
    }

    /** Removes an enrolled SMS MFA factor from the current Firebase user. */
    suspend fun unenrollMfaFactor(factorUid: String): MfaActionResult {
        if (!isOnlineProvider()) return MfaActionResult.Error("You appear to be offline.")
        val user = resolveAuth()?.currentUser
            ?: return MfaActionResult.Error("Sign in with Firebase first to manage SMS 2FA.")
        val target = user.multiFactor.enrolledFactors.firstOrNull { it.uid == factorUid }
            ?: return MfaActionResult.Error("That SMS factor is no longer enrolled.")

        return try {
            user.multiFactor.unenroll(target).await()
            MfaActionResult.Success(
                message = "SMS two-factor authentication removed.",
                factors = user.extractSmsFactors()
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthRecentLoginRequiredException) {
            MfaActionResult.RecentLoginRequired("For security, sign out and sign back in before removing SMS 2FA.")
        } catch (e: FirebaseNetworkException) {
            MfaActionResult.Error("You appear to be offline. Connect and try again.")
        } catch (e: FirebaseAuthException) {
            MfaActionResult.Error(friendlyPhoneError(e))
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected MFA unenroll error", e)
            MfaActionResult.Error("Could not remove SMS 2FA factor.")
        }
    }

    /**
     * Sends an SMS verification code strictly to the signed-in user's linked phone number
     * for local Forgot-PIN recovery reauthentication. Never logs phone numbers or codes.
     */
    fun sendRecoveryVerificationCode(
        context: Context,
        expectedUid: String,
        isResend: Boolean,
        onEvent: (SmsCodeDispatchEvent) -> Unit
    ) {
        if (!isOnlineProvider()) {
            onEvent(SmsCodeDispatchEvent.Failed("You appear to be offline. Connect to the internet to receive an SMS code."))
            return
        }
        val activity = context.findActivity()
        if (activity == null) {
            onEvent(SmsCodeDispatchEvent.Failed("Unable to launch SMS verification right now."))
            return
        }
        val auth = resolveAuth()
        if (auth == null) {
            onEvent(SmsCodeDispatchEvent.Failed("Phone verification is not configured on this device."))
            return
        }
        val currentUser = auth.currentUser
        if (currentUser == null || expectedUid.isBlank() || currentUser.uid != expectedUid) {
            onEvent(SmsCodeDispatchEvent.Failed("Your phone session expired. Sign in again to verify your identity."))
            return
        }
        val linkedPhone = currentUser.phoneNumber?.trim().orEmpty()
        if (linkedPhone.isBlank()) {
            onEvent(SmsCodeDispatchEvent.Failed("No verified phone number is linked to this account."))
            return
        }

        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                // Require explicit OTP or manual confirmation without leaking tokens
                Log.i(TAG, "Recovery SMS auto-retrieval available; awaiting confirmation.")
            }

            override fun onVerificationFailed(e: FirebaseException) {
                Log.w(TAG, "Recovery SMS dispatch failed: ${e::class.java.simpleName}")
                onEvent(SmsCodeDispatchEvent.Failed(friendlyPhoneError(e)))
            }

            override fun onCodeSent(
                verificationId: String,
                token: PhoneAuthProvider.ForceResendingToken
            ) {
                recoveryResendToken = token
                onEvent(SmsCodeDispatchEvent.CodeSent(verificationId))
            }

            override fun onCodeAutoRetrievalTimeOut(verificationId: String) {
                Log.i(TAG, "Recovery SMS auto-retrieval timed out; manual entry remains available.")
            }
        }

        val builder = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber(linkedPhone)
            .setTimeout(SMS_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)
        if (isResend) {
            recoveryResendToken?.let { builder.setForceResendingToken(it) }
        }
        PhoneAuthProvider.verifyPhoneNumber(builder.build())
    }

    /** Reauthenticates the linked phone Firebase user via SMS OTP for Forgot-PIN recovery. */
    suspend fun verifyRecoverySmsCode(
        expectedUid: String,
        verificationId: String,
        smsCode: String
    ): PinRecoveryAuthResult {
        val codeErr = ProfileValidation.validateOtpCode(smsCode)
        if (codeErr != null) return PinRecoveryAuthResult.Failed(codeErr)
        if (verificationId.isBlank()) {
            return PinRecoveryAuthResult.Failed("Request an SMS verification code first.")
        }
        if (!isOnlineProvider()) return PinRecoveryAuthResult.Offline()
        val auth = resolveAuth()
            ?: return PinRecoveryAuthResult.Unavailable("Authentication service is unavailable on this device.")
        val currentUser = auth.currentUser
            ?: return PinRecoveryAuthResult.SessionExpired("Your phone session expired. Sign in again to verify your identity.")
        if (expectedUid.isBlank() || currentUser.uid != expectedUid) {
            return PinRecoveryAuthResult.Failed("The active phone session does not match this workspace account.")
        }
        return try {
            val credential = PhoneAuthProvider.getCredential(verificationId, smsCode.trim())
            val res = currentUser.reauthenticateAndRetrieveData(credential).await()
            recoveryResendToken = null
            if (res.user?.uid != expectedUid) {
                PinRecoveryAuthResult.Failed("Verification did not match this workspace account.")
            } else {
                PinRecoveryAuthResult.Verified(PinRecoveryMethod.PHONE_SMS_REAUTH)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: FirebaseTooManyRequestsException) {
            PinRecoveryAuthResult.Throttled()
        } catch (_: FirebaseNetworkException) {
            PinRecoveryAuthResult.Offline()
        } catch (_: FirebaseAuthInvalidCredentialsException) {
            PinRecoveryAuthResult.Failed("Invalid or expired SMS code. Please check the code and try again.")
        } catch (e: FirebaseAuthException) {
            Log.w(TAG, "Recovery SMS reauth error (${e.errorCode})")
            when (e.errorCode) {
                "ERROR_USER_TOKEN_EXPIRED", "ERROR_INVALID_USER_TOKEN" ->
                    PinRecoveryAuthResult.SessionExpired("Your phone session expired. Sign in again to verify your identity.")
                "ERROR_TOO_MANY_REQUESTS" -> PinRecoveryAuthResult.Throttled()
                else -> PinRecoveryAuthResult.Failed(friendlyPhoneError(e))
            }
        } catch (_: Exception) {
            PinRecoveryAuthResult.Failed("SMS verification failed. Please try again.")
        }
    }

    private fun FirebaseUser.extractSmsFactors(): List<MfaFactorInfo> {
        return multiFactor.enrolledFactors.mapNotNull { info ->
            val phone = info as? PhoneMultiFactorInfo ?: return@mapNotNull null
            MfaFactorInfo(
                uid = phone.uid,
                phoneNumberMasked = ProfileValidation.maskPhoneNumber(phone.phoneNumber),
                displayName = phone.displayName?.takeIf { it.isNotBlank() } ?: "SMS Verification",
                enrollmentTimestampSec = phone.enrollmentTimestamp
            )
        }
    }

    private fun FirebaseUser.toPhoneOrGoogleSession(rememberedDevice: Boolean): AuthSession {
        val hasGoogleProvider = providerData.any { it.providerId == "google.com" }
        val mode = if (hasGoogleProvider) AuthMode.GOOGLE_FIREBASE else AuthMode.PHONE_FIREBASE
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

    private fun friendlyPhoneError(e: FirebaseException): String {
        if (e is FirebaseTooManyRequestsException) {
            return "SMS quota or rate limit reached. Please wait before requesting another code."
        }
        if (e is FirebaseNetworkException) {
            return "Network error while contacting Firebase. Check your connection."
        }
        val projectId = try {
            resolveAuth()?.app?.options?.projectId
        } catch (_: Exception) {
            null
        }
        val rawMsg = e.message.orEmpty()
        describePhoneServerError(rawMsg, projectId)?.let { return it }
        if (e is FirebaseAuthException) {
            return when (e.errorCode) {
                "ERROR_INVALID_PHONE_NUMBER" -> "Enter a valid phone number for the selected country."
                "ERROR_INVALID_VERIFICATION_CODE" -> "That 6-digit SMS code is incorrect. Please check and try again."
                "ERROR_SESSION_EXPIRED" -> "The verification code expired. Request a new SMS code."
                "ERROR_QUOTA_EXCEEDED" -> "SMS verification quota exceeded for this project. Try again later."
                "ERROR_OPERATION_NOT_ALLOWED" -> describeOperationNotAllowed(rawMsg, projectId)
                "ERROR_MISSING_CLIENT_IDENTIFIER", "ERROR_CAPTCHA_CHECK_FAILED" ->
                    "Device verification failed. Confirm your SHA-1 & SHA-256 fingerprints are registered in Firebase Console."
                "ERROR_SECOND_FACTOR_ALREADY_ENROLLED" -> "This phone number is already enrolled for SMS 2FA."
                "ERROR_MAXIMUM_SECOND_FACTOR_COUNT_EXCEEDED" -> "Maximum number of 2FA factors already enrolled."
                "ERROR_UNVERIFIED_EMAIL" -> "Verify your email address before enrolling in SMS 2FA."
                "ERROR_REQUIRES_RECENT_LOGIN" -> "Please sign out and sign back in before updating SMS 2FA."
                else -> e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Phone verification failed. Please try again."
            }
        }
        return e.localizedMessage?.takeIf { it.isNotBlank() }
            ?: "Phone verification failed. Please try again."
    }
}
