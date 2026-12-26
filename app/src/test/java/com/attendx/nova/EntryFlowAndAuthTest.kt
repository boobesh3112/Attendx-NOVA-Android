package com.attendx.nova

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.attendx.nova.data.AttendXRepository
import com.attendx.nova.data.AuthProfilePrefillHelper
import com.attendx.nova.data.AuthService
import com.attendx.nova.data.EntryFlowRouter
import com.attendx.nova.data.FirebaseConfigChecker
import com.attendx.nova.data.FirebaseGoogleAuthService
import com.attendx.nova.data.PasswordPolicyValidator
import com.attendx.nova.data.ProfileValidation
import com.attendx.nova.data.UnavailableFirebaseAuthService
import com.attendx.nova.model.AppEntryStage
import com.attendx.nova.model.AppPreferences
import com.attendx.nova.model.AuthMode
import com.attendx.nova.model.AuthProviderConfigStatus
import com.attendx.nova.model.AuthResult
import com.attendx.nova.model.AuthSession
import com.attendx.nova.model.ClassProfile
import com.attendx.nova.model.PasswordResetResult
import com.attendx.nova.model.SecuritySetupState
import com.attendx.nova.model.Student
import com.attendx.nova.viewmodel.AttendXViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EntryFlowAndAuthTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("attendx_nova_v2", 0).edit().clear().commit()
        app.getSharedPreferences("attendx_auth_private", 0).edit().clear().commit()
        app.getSharedPreferences("attendx_security_private", 0).edit().clear().commit()
    }

    @Test
    fun firstLaunchRoutesIntroToWelcomeAndNeverBypassesAuth() {
        val next = EntryFlowRouter.stageAfterIntro(
            session = AuthSession(),
            onboardingCompleted = false,
            hasExistingLocalData = false,
            migrationConfirmed = false,
            security = SecuritySetupState(),
            biometricReadyOnDevice = false,
            sessionUnlockedInMemory = false
        )
        assertEquals(AppEntryStage.WELCOME, next)
    }

    @Test
    fun returningAuthenticatedUserWithPinRoutesToAppLockThenDashboard() {
        val session = AuthSession(isAuthenticated = true, mode = AuthMode.LOCAL_ONLY, displayName = "Asha")
        val sec = SecuritySetupState(pinConfigured = true, biometricFallbackAcknowledged = true)

        assertEquals(
            AppEntryStage.APP_LOCK,
            EntryFlowRouter.stageAfterIntro(session, true, true, true, sec, false, sessionUnlockedInMemory = false)
        )
        assertEquals(
            AppEntryStage.DASHBOARD,
            EntryFlowRouter.stageAfterIntro(session, true, true, true, sec, false, sessionUnlockedInMemory = true)
        )
    }

    @Test
    fun existingLocalDataWithoutMigrationConfirmationGatesBeforeOnboardingOrDashboard() {
        val next = EntryFlowRouter.stageAfterAuth(
            onboardingCompleted = true,
            hasExistingLocalData = true,
            migrationConfirmed = false,
            security = SecuritySetupState(pinConfigured = true),
            biometricReadyOnDevice = false,
            sessionUnlockedInMemory = true
        )
        assertEquals(AppEntryStage.MIGRATION_CONFIRM, next)
    }

    @Test
    fun resumeStepClampsAndProtectsConsentAndLegacySecurity() {
        // Without consent accepted, cannot jump ahead of step 1 (index 0)
        assertEquals(0, EntryFlowRouter.resolveOnboardingStartStep(4, false, false, SecuritySetupState(), false))
        // With consent accepted, resumes at persisted step clamped 0..6
        assertEquals(3, EntryFlowRouter.resolveOnboardingStartStep(3, false, true, SecuritySetupState(), false))
        assertEquals(6, EntryFlowRouter.resolveOnboardingStartStep(99, false, true, SecuritySetupState(), false))
        // Legacy completed user missing mandatory PIN jumps directly to Step 3 Security (index 2)
        assertEquals(2, EntryFlowRouter.resolveOnboardingStartStep(0, true, true, SecuritySetupState(), false))
    }

    @Test
    fun passwordPolicyValidatorEnforcesAllRules() {
        val weak = PasswordPolicyValidator.evaluate("abc", "abc")
        assertFalse(weak.lengthValid)
        assertFalse(weak.hasUppercase)
        assertFalse(weak.hasNumber)
        assertFalse(weak.hasSpecial)
        assertFalse(weak.isReadyForSignUp)

        val tooLong = PasswordPolicyValidator.evaluate("Abcdef1!234567890", "Abcdef1!234567890")
        assertFalse(tooLong.lengthValid)

        val mismatch = PasswordPolicyValidator.evaluate("ValidPass1!", "ValidPass2!")
        assertTrue(mismatch.lengthValid && mismatch.hasUppercase && mismatch.hasNumber && mismatch.hasSpecial)
        assertFalse(mismatch.matchesConfirmation)
        assertFalse(mismatch.isReadyForSignUp)

        val strong = PasswordPolicyValidator.evaluate("ValidPass1!", "ValidPass1!")
        assertTrue(strong.isReadyForSignUp)
        assertEquals("Strong", strong.strengthLabel)
    }

    @Test
    fun authProfilePrefillNeverOverwritesManualUserEdits() {
        val existingDefault = ClassProfile(repName = "Class Representative", repEmail = "")
        val session = AuthSession(isAuthenticated = true, mode = AuthMode.GOOGLE_FIREBASE, displayName = "Priya Nair", email = "priya@college.edu")
        val merged1 = AuthProfilePrefillHelper.mergeIntoProfile(existingDefault, session)
        assertEquals("Priya Nair", merged1.repName)
        assertEquals("priya@college.edu", merged1.repEmail)

        val manual = ClassProfile(repName = "Boobesh", repEmail = "custom@campus.edu")
        val merged2 = AuthProfilePrefillHelper.mergeIntoProfile(manual, session)
        assertEquals("Boobesh", merged2.repName)
        assertEquals("custom@campus.edu", merged2.repEmail)
    }

    @Test
    fun unavailableFirebaseAuthServiceReportsOfflineAndNotConfiguredHonestly() = runBlocking {
        var online = false
        val svc = UnavailableFirebaseAuthService(
            configStatusProvider = {
                AuthProviderConfigStatus(false, false, listOf("google-services.json"))
            },
            isOnlineProvider = { online }
        )

        assertTrue(svc.signInWithEmail("a@b.com", "Pass1234!", true) is AuthResult.Offline)
        assertTrue(svc.signInWithGoogle(false) is AuthResult.Offline)

        online = true
        assertTrue(svc.signInWithEmail("bad-email", "Pass1234!", true) is AuthResult.Error)
        assertTrue(svc.signInWithEmail("a@b.com", "Pass1234!", true) is AuthResult.NotConfigured)
        assertTrue(svc.signUpWithEmail("Asha", "a@b.com", "ValidPass1!") is AuthResult.NotConfigured)
        assertTrue(svc.signInWithGoogle(true) is AuthResult.NotConfigured)
        assertFalse(svc.sendPasswordReset("a@b.com").sent)
    }

    @Test
    fun viewModelHandlesGoogleResultDoublesAndPreservesLocalDataOnSignOut() = runBlocking {
        val vm = AttendXViewModel(app)
        var nextGoogle: AuthResult = AuthResult.Cancelled
        vm.overrideAuthServiceForTesting(object : AuthService {
            override fun configStatus() = AuthProviderConfigStatus(true, true, emptyList())
            override suspend fun signInWithEmail(email: String, password: String, rememberDevice: Boolean) = AuthResult.Cancelled
            override suspend fun signUpWithEmail(fullName: String, email: String, password: String) = AuthResult.Cancelled
            override suspend fun signInWithGoogle(isSignUp: Boolean) = nextGoogle
            override suspend fun sendPasswordReset(email: String) = PasswordResetResult(false, "disabled")
            override suspend fun signOut() = Unit
        })

        // Seed a local student first
        vm.upsertStudent(Student(name = "Karthik", rollNumber = "22AD01"))
        assertEquals(1, vm.state.value.students.size)

        // Cancelled & Conflict stay unauthenticated
        assertTrue(vm.authenticateWithGoogle(app, false) is AuthResult.Cancelled)
        assertFalse(vm.state.value.authSession.isAuthenticated)

        nextGoogle = AuthResult.AccountConflict("Account exists with email/password.")
        assertTrue(vm.authenticateWithGoogle(app, false) is AuthResult.AccountConflict)
        assertFalse(vm.state.value.authSession.isAuthenticated)

        // Success moves to MIGRATION_CONFIRM because local student already exists
        nextGoogle = AuthResult.Success(
            AuthSession(
                isAuthenticated = true,
                mode = AuthMode.GOOGLE_FIREBASE,
                userId = "uid_1",
                displayName = "Karthik Rep",
                email = "rep@college.edu"
            )
        )
        assertTrue(vm.authenticateWithGoogle(app, false) is AuthResult.Success)
        assertEquals(AppEntryStage.MIGRATION_CONFIRM, vm.state.value.entryStage)

        // Confirm migration keeps existing local data intact and proceeds to onboarding
        vm.confirmLocalMigration()
        assertEquals(AppEntryStage.ONBOARDING, vm.state.value.entryStage)
        assertEquals(1, vm.state.value.students.size)

        // Sign out returns to AUTH without deleting local student records
        vm.signOutKeepLocalData()
        assertEquals(AppEntryStage.AUTH, vm.state.value.entryStage)
        assertFalse(vm.state.value.authSession.isAuthenticated)
        assertEquals(1, vm.state.value.students.size)
    }

    @Test
    fun firebaseConfigCheckerDetectsGoogleServicesResources() {
        val status = FirebaseConfigChecker.inspect(app)
        assertTrue(status.firebaseConfigured)
        assertTrue(status.googleSignInConfigured)
        assertTrue(status.missingRequirements.isEmpty())
    }

    @Test
    fun firebaseGoogleAuthServiceHandlesOfflineAndHonestEmailStatus() = runBlocking {
        var online = false
        val svc = FirebaseGoogleAuthService(
            appContext = app,
            isOnlineProvider = { online }
        )

        assertTrue(svc.signInWithGoogleInteractive(app, false) is AuthResult.Offline)
        assertTrue(svc.attemptAutoSignIn(app) is AuthResult.Cancelled)
        assertTrue(svc.signInWithEmail("rep@college.edu", "ValidPass1!", true) is AuthResult.Offline)

        online = true
        // Application context has no Activity, so interactive sign-in fails safely without crashing
        assertTrue(svc.signInWithGoogleInteractive(app, false) is AuthResult.Error)
        // Email/Password is honestly reported without leaking developer Console setup details
        val emailResult = svc.signInWithEmail("rep@college.edu", "ValidPass1!", true)
        assertTrue(emailResult is AuthResult.NotConfigured)
        val emailMsg = (emailResult as AuthResult.NotConfigured).message
        assertFalse(emailMsg.contains("Firebase Console", ignoreCase = true))
        assertTrue(emailMsg.contains("Google", ignoreCase = true))
        val signUpResult = svc.signUpWithEmail("Priya Nair", "rep@college.edu", "ValidPass1!")
        assertTrue(signUpResult is AuthResult.NotConfigured)
        val signUpMsg = (signUpResult as AuthResult.NotConfigured).message
        assertFalse(signUpMsg.contains("Firebase Console", ignoreCase = true))
        assertTrue(signUpMsg.contains("Google", ignoreCase = true))
        val resetResult = svc.sendPasswordReset("rep@college.edu")
        assertFalse(resetResult.sent)
        assertFalse(resetResult.message.contains("Firebase Console", ignoreCase = true))
    }

    @Test
    fun saveOnboardingDraftPreferencesPreservesStepAndConsent() {
        val vm = AttendXViewModel(app)
        vm.saveOnboardingConsent(termsAccepted = true, privacyAccepted = true)
        vm.updateOnboardingStep(4)

        // Simulate stale draft copy from Step 5 accent selection
        vm.saveOnboardingDraftPreferences(
            AppPreferences(
                accentName = "PINK",
                onboardingStepIndex = 0,
                termsAccepted = false,
                privacyAccepted = false,
                onboardingCompleted = false
            )
        )

        val prefs = vm.state.value.preferences
        assertEquals("PINK", prefs.accentName)
        assertEquals(4, prefs.onboardingStepIndex)
        assertTrue(prefs.termsAccepted)
        assertTrue(prefs.privacyAccepted)
        assertEquals(4, vm.state.value.resolvedOnboardingStep)
    }

    @Test
    fun phoneAndOtpValidatorsEnforceE164AndMaskPhoneNumbers() {
        assertEquals("+91987654321099", ProfileValidation.filterE164PhoneInput("ab+91 98765-43210+99"))
        assertEquals("+123456789012345", ProfileValidation.filterE164PhoneInput("+1234567890123456789"))
        assertEquals(null, ProfileValidation.validateE164Phone("+919876543210"))
        assertTrue(ProfileValidation.validateE164Phone("9876543210") != null)
        assertTrue(ProfileValidation.validateE164Phone("+12345") != null)

        assertEquals("123456", ProfileValidation.filterOtpInput("12a3b456789"))
        assertEquals(null, ProfileValidation.validateOtpCode("123456"))
        assertTrue(ProfileValidation.validateOtpCode("12345") != null)

        assertEquals("+••••••3210", ProfileValidation.maskPhoneNumber("+919876543210"))
    }

    @Test
    fun phoneFirebaseSessionPersistsAndPrefillsProfileWithoutOverwritingManualEdits() {
        val repo = AttendXRepository(app)
        val phoneSession = AuthSession(
            isAuthenticated = true,
            mode = AuthMode.PHONE_FIREBASE,
            userId = "phone_uid_1",
            phoneNumber = "+919876543210",
            rememberedDevice = true,
            signedInAtMs = 1_700_000_000_000L
        )
        assertTrue(phoneSession.isCloudAuthenticated)
        repo.saveAuthSession(phoneSession)

        val restored = repo.loadAuthSession()
        assertEquals(AuthMode.PHONE_FIREBASE, restored.mode)
        assertEquals("+919876543210", restored.phoneNumber)

        val mergedEmpty = AuthProfilePrefillHelper.mergeIntoProfile(ClassProfile(), restored)
        assertEquals("+919876543210", mergedEmpty.phone)

        val mergedManual = AuthProfilePrefillHelper.mergeIntoProfile(
            ClassProfile(phone = "+911111111111"),
            restored
        )
        assertEquals("+911111111111", mergedManual.phone)
    }

    @Test
    fun describeOperationNotAllowed_distinguishesRegionPolicyMfaAndDisabledProvider() {
        val regionMsg = com.attendx.nova.data.FirebasePhoneAndMfaService.describeOperationNotAllowed(
            "SMS unable to be sent until this region enabled by the app developer.",
            "gen-lang-client-0879089178"
        )
        assertTrue(regionMsg.contains("SMS region policy"))
        assertTrue(regionMsg.contains("gen-lang-client-0879089178"))

        val mfaMsg = com.attendx.nova.data.FirebasePhoneAndMfaService.describeOperationNotAllowed(
            "Multi-factor authentication is not enabled for this project.",
            "gen-lang-client-0879089178"
        )
        assertTrue(mfaMsg.contains("Multi-Factor Authentication"))
        assertTrue(mfaMsg.contains("gen-lang-client-0879089178"))

        val disabledMsg = com.attendx.nova.data.FirebasePhoneAndMfaService.describeOperationNotAllowed(
            "The given sign-in provider is disabled for this Firebase project.",
            "gen-lang-client-0879089178"
        )
        assertTrue(disabledMsg.contains("Phone Authentication is disabled"))
        assertTrue(disabledMsg.contains("gen-lang-client-0879089178"))
    }

    @Test
    fun phoneValidationAndErrors_catchTooShortAndBillingNotEnabled() {
        assertTrue(ProfileValidation.validateE164Phone("+9198765432") != null)
        assertEquals(null, ProfileValidation.validateE164Phone("+919876543210"))
        assertTrue(ProfileValidation.validateE164Phone("+141555501") != null)
        assertEquals(null, ProfileValidation.validateE164Phone("+14155550100"))

        val billingMsg = com.attendx.nova.data.FirebasePhoneAndMfaService.describePhoneServerError(
            "unknown status code: 17499 BILLING_NOT_ENABLED",
            "gen-lang-client-0879089178"
        )
        assertTrue(billingMsg != null && billingMsg.contains("Blaze") && billingMsg.contains("gen-lang-client-0879089178"))

        val shortMsg = com.attendx.nova.data.FirebasePhoneAndMfaService.describePhoneServerError(
            "unknown status code: 17042 TOO_SHORT",
            "gen-lang-client-0879089178"
        )
        assertTrue(shortMsg != null && shortMsg.contains("too short"))
    }

    @Test
    fun signUpPasswordFeedbackPolicy_handlesEmptyTypePasteClearConfirmAndSubmit() {
        val policy = com.attendx.nova.data.SignUpPasswordFeedbackPolicy

        // 1. Initial empty state: strength meter, requirements panel, and match row all hidden
        val initial = policy.evaluate(password = "", confirmation = "", submitted = false)
        assertFalse(initial.showStrengthMeter)
        assertFalse(initial.showRequirementsPanel)
        assertFalse(initial.showMatchRow)
        assertEquals(null, initial.passwordError)
        assertEquals(null, initial.confirmError)

        // 2. Typing first character reveals strength meter & requirements, match row stays hidden
        val typing = policy.evaluate(password = "a", confirmation = "", submitted = false)
        assertTrue(typing.showStrengthMeter)
        assertTrue(typing.showRequirementsPanel)
        assertFalse(typing.showMatchRow)
        assertFalse(typing.policy.lengthValid)
        assertFalse(typing.policy.hasUppercase)
        assertFalse(typing.policy.hasNumber)
        assertFalse(typing.policy.hasSpecial)

        // 3. Pasting a complete strong password updates strength live; match row still hidden until confirm typed
        val pasted = policy.evaluate(password = "AttendX1!", confirmation = "", submitted = false)
        assertTrue(pasted.showStrengthMeter)
        assertTrue(pasted.showRequirementsPanel)
        assertFalse(pasted.showMatchRow)
        assertEquals(4, pasted.policy.strengthScore)
        assertEquals("Strong", pasted.policy.strengthLabel)
        assertFalse(pasted.policy.matchesConfirmation)

        // 4. Typing a mismatched confirmation shows match row as false + inline confirm error
        val mismatch = policy.evaluate(password = "AttendX1!", confirmation = "AttendX2!", submitted = false)
        assertTrue(mismatch.showMatchRow)
        assertFalse(mismatch.policy.matchesConfirmation)
        assertEquals("Passwords do not match.", mismatch.confirmError)

        // 5. Typing a matching confirmation shows match row as true and clears confirm error
        val matched = policy.evaluate(password = "AttendX1!", confirmation = "AttendX1!", submitted = false)
        assertTrue(matched.showMatchRow)
        assertTrue(matched.policy.matchesConfirmation)
        assertEquals(null, matched.confirmError)

        // 5b. Changing Password after match updates match row immediately to false
        val passwordEdited = policy.evaluate(password = "AttendX1!?", confirmation = "AttendX1!", submitted = false)
        assertTrue(passwordEdited.showMatchRow)
        assertFalse(passwordEdited.policy.matchesConfirmation)
        assertEquals("Passwords do not match.", passwordEdited.confirmError)

        // 5c. Clearing Confirm Password hides match row again while keeping requirements panel visible
        val confirmCleared = policy.evaluate(password = "AttendX1!", confirmation = "", submitted = false)
        assertTrue(confirmCleared.showStrengthMeter)
        assertTrue(confirmCleared.showRequirementsPanel)
        assertFalse(confirmCleared.showMatchRow)
        assertEquals(null, confirmCleared.confirmError)

        // 6. Clearing password hides strength meter, requirements panel, and match row again
        val cleared = policy.evaluate(password = "", confirmation = "", submitted = false)
        assertFalse(cleared.showStrengthMeter)
        assertFalse(cleared.showRequirementsPanel)
        assertFalse(cleared.showMatchRow)

        val clearedWithConfirmRemaining = policy.evaluate(password = "", confirmation = "AttendX1!", submitted = false)
        assertFalse(clearedWithConfirmRemaining.showStrengthMeter)
        assertFalse(clearedWithConfirmRemaining.showRequirementsPanel)
        assertFalse(clearedWithConfirmRemaining.showMatchRow)
        assertEquals("Passwords do not match.", clearedWithConfirmRemaining.confirmError)

        // 7. Submitting an empty password keeps panel hidden but shows clear inline validation errors
        val emptySubmit = policy.evaluate(password = "", confirmation = "", submitted = true)
        assertFalse(emptySubmit.showStrengthMeter)
        assertFalse(emptySubmit.showRequirementsPanel)
        assertFalse(emptySubmit.showMatchRow)
        assertTrue(emptySubmit.passwordError != null && emptySubmit.passwordError.contains("required", ignoreCase = true))
        assertEquals("Please confirm your password.", emptySubmit.confirmError)

        // 8. Submitting a weak password keeps panel visible and reports inline error
        val weakSubmit = policy.evaluate(password = "abc", confirmation = "abc", submitted = true)
        assertTrue(weakSubmit.showRequirementsPanel)
        assertTrue(weakSubmit.showMatchRow)
        assertEquals("Meet all password requirements below.", weakSubmit.passwordError)

        // 9. Over-length password reports max length immediately
        val tooLong = policy.evaluate(password = "AttendX1!23456789", confirmation = "", submitted = false)
        assertTrue(tooLong.showRequirementsPanel)
        assertFalse(tooLong.policy.lengthValid)
        assertTrue(tooLong.passwordError != null && tooLong.passwordError.contains("Maximum 16"))
    }
}
