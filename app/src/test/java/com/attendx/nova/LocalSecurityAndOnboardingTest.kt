package com.attendx.nova

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import com.attendx.nova.data.AttendXRepository
import com.attendx.nova.data.BackupCodec
import com.attendx.nova.data.BiometricHardwareStatus
import com.attendx.nova.data.CredentialVerifier
import com.attendx.nova.data.EntryFlowRouter
import com.attendx.nova.data.LocalSecurityManager
import com.attendx.nova.data.OnboardingValidation
import com.attendx.nova.data.PersistedData
import com.attendx.nova.data.PinRecoveryPolicy
import com.attendx.nova.data.PinSetupStage
import com.attendx.nova.data.PinSetupState
import com.attendx.nova.model.AppEntryStage
import com.attendx.nova.model.AppPreferences
import com.attendx.nova.model.AttendanceSession
import com.attendx.nova.model.AttendanceStatus
import com.attendx.nova.model.AuthMode
import com.attendx.nova.model.AuthProviderConfigStatus
import com.attendx.nova.model.AuthSession
import com.attendx.nova.model.ClassProfile
import com.attendx.nova.model.Period
import com.attendx.nova.model.PinRecoveryMethod
import com.attendx.nova.model.Student
import com.attendx.nova.viewmodel.AttendXViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocalSecurityAndOnboardingTest {

    private lateinit var app: Application
    private lateinit var security: LocalSecurityManager

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences(LocalSecurityManager.SECURITY_PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
        security = LocalSecurityManager(app)
    }

    @Test
    fun credentialVerifierUsesSaltedPbkdf2AndConstantTimeCheck() {
        val h1 = CredentialVerifier.hashPin("4829")
        val h2 = CredentialVerifier.hashPin("4829")
        assertNotEquals("Same PIN must produce distinct salts", h1.saltBase64, h2.saltBase64)
        assertNotEquals("Same PIN must produce distinct hashes", h1.hashBase64, h2.hashBase64)

        assertTrue(CredentialVerifier.verifyPin("4829", h1.saltBase64, h1.hashBase64))
        assertFalse(CredentialVerifier.verifyPin("4820", h1.saltBase64, h1.hashBase64))
    }

    @Test
    fun weakPinAndPatternValidationBehaveCorrectly() {
        assertTrue(CredentialVerifier.isWeakPin("1111"))
        assertTrue(CredentialVerifier.isWeakPin("1234"))
        assertTrue(CredentialVerifier.isWeakPin("6543"))
        assertTrue(CredentialVerifier.isWeakPin("123456"))
        assertTrue(CredentialVerifier.isWeakPin("999999"))
        assertFalse(CredentialVerifier.isWeakPin("4829"))
        assertFalse(CredentialVerifier.isWeakPin("482917"))

        assertNotNull(CredentialVerifier.validateNewPin("123", "123"))
        assertNotNull(CredentialVerifier.validateNewPin("12345", "12345"))
        assertNotNull(CredentialVerifier.validateNewPin("4829", "4820"))
        assertNotNull(CredentialVerifier.validateNewPin("4829", "4829", expectedLength = 6))
        assertNotNull(CredentialVerifier.validateNewPin("482917", "482917", expectedLength = 4))
        assertNull(CredentialVerifier.validateNewPin("4829", "4829", expectedLength = 4))
        assertNull(CredentialVerifier.validateNewPin("482917", "482917", expectedLength = 6))

        assertNotNull(CredentialVerifier.validateNewPattern(listOf(0, 1, 2)))
        assertNotNull(CredentialVerifier.validateNewPattern(listOf(0, 1, 1, 2)))
        assertNull(CredentialVerifier.validateNewPattern(listOf(0, 1, 4, 7)))
    }

    @Test
    fun pinSetupStateRequiresExplicitSelectionAndClearsEntriesOnLengthSwitch() {
        // Never defaults silently to 4 or 6 digits
        var state = PinSetupState()
        assertNull(state.selectedLength)
        assertFalse(state.canSubmit)
        assertTrue(state.instructionText.contains("Choose 4 digits or 6 digits"))
        // Typing before choosing a length is ignored
        state = state.updateInput("4829")
        assertEquals("", state.activePin)

        // Choose 4 digits, verify exact instruction and gating
        state = state.selectLength(4)
        assertEquals(4, state.selectedLength)
        assertEquals("Enter your 4-digit PIN", state.instructionText)
        assertNull(state.lengthChangedNotice)

        state = state.updateInput("482")
        assertFalse("Next must stay disabled until all 4 digits are entered", state.canSubmit)
        state = state.updateInput("482999")
        assertEquals("4829", state.activePin)
        assertTrue(state.canSubmit)

        // Advance to confirmation stage
        val (confirm4, saved1) = state.advanceOrSave { _, _, _ -> null }
        assertFalse(saved1)
        assertEquals(PinSetupStage.CONFIRM, confirm4.stage)
        assertEquals("Re-enter your 4-digit PIN to confirm", confirm4.instructionText)
        assertEquals("Save PIN", confirm4.submitLabel)

        // Switching from 4 -> 6 during confirmation clears both entries and shows brief notice
        val switchedTo6 = confirm4.selectLength(6)
        assertEquals(6, switchedTo6.selectedLength)
        assertEquals(PinSetupStage.CREATE, switchedTo6.stage)
        assertEquals("", switchedTo6.firstPin)
        assertEquals("", switchedTo6.activePin)
        assertNotNull(switchedTo6.lengthChangedNotice)
        assertEquals("Enter your 6-digit PIN", switchedTo6.instructionText)

        // Complete 6-digit mismatch resets cleanly to CREATE
        val typed6 = switchedTo6.updateInput("482917")
        val (confirm6, saved2) = typed6.advanceOrSave { _, _, _ -> null }
        assertFalse(saved2)
        val (mismatch, saved3) = confirm6.updateInput("482910").advanceOrSave { _, _, _ -> null }
        assertFalse(saved3)
        assertEquals(PinSetupStage.CREATE, mismatch.stage)
        assertEquals("", mismatch.firstPin)
        assertEquals("", mismatch.activePin)
        assertTrue(mismatch.errorMessage!!.contains("do not match"))

        // Complete 6-digit match persists via LocalSecurityManager
        val (confirm6Ok, _) = mismatch.updateInput("482917").advanceOrSave { p, c, len ->
            security.setPin(p, c, expectedLength = len)
        }
        val (_, savedOk) = confirm6Ok.updateInput("482917").advanceOrSave { p, c, len ->
            security.setPin(p, c, expectedLength = len)
        }
        assertTrue(savedOk)
        val stored = security.loadState()
        assertTrue(stored.pinConfigured)
        assertEquals(6, stored.pinLength)
    }

    @Test
    fun bothPinLengthsWorkForCreateUnlockChangeAndReset() {
        // Create 4-digit PIN
        assertNull(security.setPin("4829", "4829", expectedLength = 4, nowMs = 1_000L))
        assertEquals(4, security.loadState().pinLength)
        assertTrue(security.verifyPin("4829", nowMs = 1_100L).first)
        // Wrong length is rejected cleanly
        assertFalse(security.verifyPin("482900", nowMs = 1_200L).first)
        assertEquals(0, security.loadState().failedPinAttempts)

        // Change to 6-digit PIN
        assertNull(security.setPin("739204", "739204", expectedLength = 6, nowMs = 2_000L))
        assertEquals(6, security.loadState().pinLength)
        assertFalse(security.verifyPin("4829", nowMs = 2_100L).first)
        assertTrue(security.verifyPin("739204", nowMs = 2_200L).first)

        // Change back to 4-digit PIN
        assertNull(security.setPin("9042", "9042", expectedLength = 4, nowMs = 3_000L))
        assertEquals(4, security.loadState().pinLength)
        assertTrue(security.verifyPin("9042", nowMs = 3_100L).first)

        // Reset clears credential and length metadata completely
        val cleared = security.resetSecurityCredentials()
        assertFalse(cleared.pinConfigured)
        assertNull(cleared.pinLength)
    }

    @Test
    fun legacyPinsWithoutLengthMetadataUnlockAndMigrateSafely() {
        val prefs = app.getSharedPreferences(LocalSecurityManager.SECURITY_PREFS_NAME, Context.MODE_PRIVATE)
        listOf("4829", "57291", "839204").forEach { legacyPin ->
            prefs.edit().clear().commit()
            val hashed = CredentialVerifier.hashPin(legacyPin)
            // Simulate pre-upgrade store with salt + hash ONLY (no pin_length key)
            prefs.edit()
                .putString("pin_salt_enc", hashed.saltBase64)
                .putString("pin_hash_enc", hashed.hashBase64)
                .commit()

            val before = security.loadState()
            assertTrue(before.pinConfigured)
            assertNull(before.pinLength)
            assertTrue(before.isLegacyPinLengthUnknown)

            // Wrong legacy attempt does NOT migrate length
            assertFalse(security.verifyPin("0000").first)
            assertNull(security.loadState().pinLength)

            // Real legacy PIN unlocks cleanly AND records exact length for future unlocks
            val (ok, after) = security.verifyPin(legacyPin)
            assertTrue("Legacy PIN of length ${legacyPin.length} must still unlock", ok)
            assertEquals(legacyPin.length, after.pinLength)
            assertFalse(after.isLegacyPinLengthUnknown)
            assertFalse(
                "Plaintext PIN must never be stored during migration",
                prefs.all.values.joinToString("|").contains(legacyPin)
            )
        }
    }

    @Test
    fun corruptedPinLengthMetadataFallsBackToSafeLegacyUnlock() {
        val prefs = app.getSharedPreferences(LocalSecurityManager.SECURITY_PREFS_NAME, Context.MODE_PRIVATE)
        val hashed = CredentialVerifier.hashPin("619402")
        prefs.edit()
            .putString("pin_salt_enc", hashed.saltBase64)
            .putString("pin_hash_enc", hashed.hashBase64)
            .putInt("pin_length", 99) // Corrupted / invalid metadata
            .commit()

        val state = security.loadState()
        assertTrue(state.pinConfigured)
        assertNull(state.pinLength)
        assertTrue(state.isLegacyPinLengthUnknown)

        val (ok, migrated) = security.verifyPin("619402")
        assertTrue(ok)
        assertEquals(6, migrated.pinLength)
    }

    @Test
    fun changePinWithVerificationSupportsBothDirectionsAndKeepsOldPinOnErrors() {
        // Start with a 4-digit PIN
        assertNull(security.setPin("4829", "4829", expectedLength = 4, nowMs = 1_000L))
        assertEquals(4, security.loadState().pinLength)

        // Incorrect current PIN must fail and preserve existing 4-digit PIN
        val wrongCurrentErr = security.changePinWithVerification("9999", "739204", "739204", expectedLength = 6, nowMs = 1_100L)
        assertNotNull(wrongCurrentErr)
        assertEquals(4, security.loadState().pinLength)
        assertTrue(security.verifyPin("4829", nowMs = 1_200L).first)

        // Mismatched confirmation must fail and preserve existing 4-digit PIN
        val mismatchErr = security.changePinWithVerification("4829", "739204", "739200", expectedLength = 6, nowMs = 1_300L)
        assertNotNull(mismatchErr)
        assertEquals(4, security.loadState().pinLength)
        assertTrue(security.verifyPin("4829", nowMs = 1_400L).first)

        // Valid change: 4 -> 6 digits
        assertNull(security.changePinWithVerification("4829", "739204", "739204", expectedLength = 6, nowMs = 1_500L))
        assertEquals(6, security.loadState().pinLength)
        assertFalse(security.verifyPin("4829", nowMs = 1_600L).first)
        assertTrue(security.verifyPin("739204", nowMs = 1_700L).first)

        // Valid change: 6 -> 4 digits
        assertNull(security.changePinWithVerification("739204", "8513", "8513", expectedLength = 4, nowMs = 1_800L))
        assertEquals(4, security.loadState().pinLength)
        assertFalse(security.verifyPin("739204", nowMs = 1_900L).first)
        assertTrue(security.verifyPin("8513", nowMs = 2_000L).first)
    }

    @Test
    fun saveFailureLeavesExistingPinAndLengthIntact() {
        val backing = app.getSharedPreferences(LocalSecurityManager.SECURITY_PREFS_NAME, Context.MODE_PRIVATE)
        val initialSecurity = LocalSecurityManager(app, backing)
        assertNull(initialSecurity.setPin("4829", "4829", expectedLength = 4, nowMs = 1_000L))

        val failingPrefs = object : SharedPreferences by backing {
            override fun edit(): SharedPreferences.Editor {
                val delegate = backing.edit()
                return object : SharedPreferences.Editor by delegate {
                    override fun commit(): Boolean = false
                }
            }
        }
        val failingSecurity = LocalSecurityManager(app, failingPrefs)
        val err = failingSecurity.setPin("739204", "739204", expectedLength = 6, nowMs = 2_000L)
        assertNotNull("Failed commit must surface an explicit error", err)

        // Original 4-digit PIN remains completely untouched and functional
        val after = initialSecurity.loadState()
        assertEquals(4, after.pinLength)
        assertTrue(initialSecurity.verifyPin("4829", nowMs = 2_100L).first)
        assertFalse(initialSecurity.verifyPin("739204", nowMs = 2_200L).first)
    }

    @Test
    fun pinRecoveryPolicyDistinguishesGooglePhoneAndLocalOnlyAccounts() {
        val fullConfig = AuthProviderConfigStatus(firebaseConfigured = true, googleSignInConfigured = true, missingRequirements = emptyList())
        val unconfigured = AuthProviderConfigStatus(firebaseConfigured = false, googleSignInConfigured = false, missingRequirements = listOf("missing"))

        val googleSession = AuthSession(isAuthenticated = true, mode = AuthMode.GOOGLE_FIREBASE, userId = "uid-g", email = "teacher@example.edu")
        val googleAvail = PinRecoveryPolicy.resolve(googleSession, fullConfig)
        assertEquals(PinRecoveryMethod.GOOGLE_REAUTH, googleAvail.method)
        assertTrue(googleAvail.maskedTarget.contains("@example.edu"))
        assertFalse(googleAvail.maskedTarget.contains("teacher@"))

        val phoneSession = AuthSession(isAuthenticated = true, mode = AuthMode.PHONE_FIREBASE, userId = "uid-p", phoneNumber = "+919876543210")
        val phoneAvail = PinRecoveryPolicy.resolve(phoneSession, fullConfig)
        assertEquals(PinRecoveryMethod.PHONE_SMS_REAUTH, phoneAvail.method)
        assertTrue(phoneAvail.maskedTarget.startsWith("+91"))
        assertTrue(phoneAvail.maskedTarget.endsWith("3210"))
        assertFalse(phoneAvail.maskedTarget.contains("987654"))

        // Local-only or unconfigured cloud sessions honestly report NONE (no bypass)
        val localSession = AuthSession(isAuthenticated = true, mode = AuthMode.LOCAL_ONLY, userId = "local-1")
        assertEquals(PinRecoveryMethod.NONE, PinRecoveryPolicy.resolve(localSession, fullConfig).method)
        assertEquals(PinRecoveryMethod.NONE, PinRecoveryPolicy.resolve(googleSession, unconfigured).method)
    }

    @Test
    fun recoveryThrottlesFailuresAndPreservesAllLocalAttendanceDataAcrossBothPinLengths() {
        // Seed real local attendance, student, timetable, profile, and preferences
        val repo = AttendXRepository(app)
        repo.saveAllForRestore(
            PersistedData(
                profile = ClassProfile(repName = "Asha", institution = "Nova College"),
                preferences = AppPreferences(accentName = "PINK"),
                students = listOf(Student(id = "s1", name = "Ravi", rollNumber = "22CS01")),
                periods = listOf(Period(id = "p1", label = "P1", subject = "Maths", startMinutes = 540, endMinutes = 590)),
                sessions = listOf(
                    AttendanceSession(
                        dateIso = "2026-12-26",
                        periodId = "p1",
                        entries = mapOf("s1" to AttendanceStatus.PRESENT)
                    )
                )
            )
        )
        repo.savePreferences(AppPreferences(accentName = "PINK"))
        assertNull(security.setPin("4829", "4829", expectedLength = 4, nowMs = 1_000L))
        assertNull(security.setPattern(listOf(0, 1, 4, 7)))

        // 3 failed recovery verification attempts trigger 30s recovery lockout
        security.recordRecoveryAttemptResult(verified = false, nowMs = 2_000L)
        security.recordRecoveryAttemptResult(verified = false, nowMs = 2_100L)
        val throttled = security.recordRecoveryAttemptResult(verified = false, nowMs = 2_200L)
        assertTrue(throttled.isRecoveryLockedOut(2_200L))
        assertEquals(30, throttled.recoveryLockoutRemainingSeconds(2_200L))

        // Verified recovery resets to 6-digit PIN (and clears throttle)
        assertNull(security.resetPinAfterRecovery("847291", "847291", expectedLength = 6, nowMs = 40_000L))
        val after6 = security.loadState()
        assertEquals(6, after6.pinLength)
        assertEquals(0, after6.recoveryFailedAttempts)
        assertFalse(after6.isRecoveryLockedOut(40_000L))
        assertTrue(after6.patternConfigured)
        assertFalse(security.verifyPin("4829", nowMs = 40_100L).first)
        assertTrue(security.verifyPin("847291", nowMs = 40_200L).first)

        // Second recovery to 4-digit PIN also works cleanly
        assertNull(security.resetPinAfterRecovery("3921", "3921", expectedLength = 4, nowMs = 50_000L))
        assertEquals(4, security.loadState().pinLength)
        assertTrue(security.verifyPin("3921", nowMs = 50_100L).first)

        // Confirm ALL local workspace records remain intact and readable
        val reloaded = repo.loadAll()
        assertEquals("Asha", reloaded.profile.repName)
        assertEquals("PINK", reloaded.preferences.accentName)
        assertEquals(1, reloaded.students.size)
        assertEquals("Ravi", reloaded.students.first().name)
        assertEquals(1, reloaded.periods.size)
        assertEquals(1, reloaded.sessions.size)
        assertEquals(AttendanceStatus.PRESENT, reloaded.sessions.first().entries["s1"])

        // Confirm zero plaintext PIN leakage anywhere in prefs
        val rawSec = app.getSharedPreferences(LocalSecurityManager.SECURITY_PREFS_NAME, Context.MODE_PRIVATE)
            .all.values.joinToString("|")
        listOf("4829", "847291", "3921").forEach { pin ->
            assertFalse("Plaintext PIN must never be stored", rawSec.contains(pin))
        }
    }

    @Test
    fun localSecurityManagerNeverStoresPlaintextAndEnforcesLockout() {
        assertNull(security.setPin("4829", "4829", nowMs = 1_000L))
        val rawPrefs = app.getSharedPreferences(LocalSecurityManager.SECURITY_PREFS_NAME, Context.MODE_PRIVATE).all
        val combined = rawPrefs.values.joinToString("|")
        assertFalse("Plaintext PIN must never be written to SharedPreferences", combined.contains("4829"))

        // 4 wrong attempts stay unlocked; 5th triggers 30s lockout
        repeat(4) { i ->
            val (ok, st) = security.verifyPin("0000", nowMs = 2_000L + i)
            assertFalse(ok)
            assertFalse(st.isLockedOut(2_000L + i))
        }
        val (ok5, lockedState) = security.verifyPin("0000", nowMs = 5_000L)
        assertFalse(ok5)
        assertTrue(lockedState.isLockedOut(5_000L))
        assertEquals(30, lockedState.lockoutRemainingSeconds(5_000L))

        // Even the correct PIN is rejected during active lockout window
        val (okDuringLock, _) = security.verifyPin("4829", nowMs = 10_000L)
        assertFalse(okDuringLock)

        // After lockout expires, correct PIN succeeds and resets attempts
        val (okAfterLock, resetState) = security.verifyPin("4829", nowMs = 40_000L)
        assertTrue(okAfterLock)
        assertEquals(0, resetState.failedPinAttempts)
        assertFalse(resetState.isLockedOut(40_000L))
    }

    @Test
    fun patternCanBeSetVerifiedAndClearedWithoutPlaintext() {
        val pattern = listOf(0, 4, 7, 8)
        assertNull(security.setPattern(pattern))
        val rawValues = app.getSharedPreferences(LocalSecurityManager.SECURITY_PREFS_NAME, Context.MODE_PRIVATE)
            .all.values.joinToString("|")
        assertFalse(rawValues.contains("0-4-7-8"))

        assertTrue(security.verifyPattern(pattern).first)
        assertFalse(security.verifyPattern(listOf(0, 1, 2, 3)).first)

        val cleared = security.clearPattern()
        assertFalse(cleared.patternConfigured)
    }

    @Test
    fun biometricFallbackRuleEnforcesPromptOrExplicitAck() {
        security.setPin("4829", "4829")
        val state = security.loadState()
        assertFalse("Biometric-ready device requires biometric OR explicit fallback ack", state.isMandatoryRequirementSatisfied(true))
        assertTrue("Device without strong biometric is satisfied by PIN alone", state.isMandatoryRequirementSatisfied(false))

        val acked = security.acknowledgeBiometricFallback(true)
        assertTrue(acked.isMandatoryRequirementSatisfied(true))
    }

    @Test
    fun exportedJsonAndBackupRulesExcludePrivateAuthAndSecurityStores() {
        val json = BackupCodec.buildBackupJson(
            PersistedData(
                profile = ClassProfile(repName = "Asha"),
                students = listOf(Student(name = "Ravi", rollNumber = "22CS01"))
            )
        )
        listOf("pin_hash", "pin_salt", "pat_hash", "password", "auth_mode").forEach { forbidden ->
            assertFalse("Backup JSON must not contain $forbidden", json.contains(forbidden, ignoreCase = true))
        }

        val backupRules = File("src/main/res/xml/backup_rules.xml").takeIf { it.exists() }
            ?: File("app/src/main/res/xml/backup_rules.xml")
        val dataRules = File("src/main/res/xml/data_extraction_rules.xml").takeIf { it.exists() }
            ?: File("app/src/main/res/xml/data_extraction_rules.xml")

        if (backupRules.exists()) {
            val content = backupRules.readText()
            assertTrue(content.contains("attendx_security_private.xml"))
            assertTrue(content.contains("attendx_auth_private.xml"))
        }
        if (dataRules.exists()) {
            val content = dataRules.readText()
            assertTrue(content.contains("attendx_security_private.xml"))
            assertTrue(content.contains("attendx_auth_private.xml"))
        }
    }

    @Test
    fun onboardingValidationCoversAllBiometricStatesAndMissingFields() {
        val validProfile = ClassProfile(
            institution = "Nova College",
            department = "AI & DS",
            className = "AIDS102"
        )
        // Accurate non-stale status copy
        assertEquals(
            "Biometrics aren’t available on this device. You can continue using your app PIN.",
            BiometricHardwareStatus.UNSUPPORTED.detail
        )
        assertEquals(
            "Biometrics aren’t available on this device. You can continue using your app PIN.",
            BiometricHardwareStatus.UNKNOWN.detail
        )
        assertFalse(BiometricHardwareStatus.READY.detail.contains("deferred", ignoreCase = true))

        // Configure a 4-digit PIN (no biometrics)
        assertNull(security.setPin("4829", "4829", expectedLength = 4))
        val pinOnly = security.loadState()

        // 1. UNSUPPORTED (no hardware / unsupported) -> does NOT block completion
        val missingUnsupported = OnboardingValidation.missingRequirementsForCompletion(
            profile = validProfile,
            termsAccepted = true,
            privacyAccepted = true,
            security = pinOnly,
            biometricStatus = BiometricHardwareStatus.UNSUPPORTED
        )
        assertTrue(missingUnsupported.isEmpty())
        assertEquals(
            "PIN: Configured · Biometrics: Unavailable",
            OnboardingValidation.securityReviewSummaryLine(pinOnly, BiometricHardwareStatus.UNSUPPORTED)
        )

        // 2. UNKNOWN (older API) -> does NOT block completion
        assertTrue(
            OnboardingValidation.missingRequirementsForCompletion(
                profile = validProfile,
                termsAccepted = true,
                privacyAccepted = true,
                security = pinOnly,
                biometricStatus = BiometricHardwareStatus.UNKNOWN
            ).isEmpty()
        )
        assertEquals(
            "PIN: Configured · Biometrics: Unavailable",
            OnboardingValidation.securityReviewSummaryLine(pinOnly, BiometricHardwareStatus.UNKNOWN)
        )

        // 3. NOT_ENROLLED (hardware present, none enrolled) -> does NOT block completion
        assertTrue(
            OnboardingValidation.missingRequirementsForCompletion(
                profile = validProfile,
                termsAccepted = true,
                privacyAccepted = true,
                security = pinOnly,
                biometricStatus = BiometricHardwareStatus.NOT_ENROLLED
            ).isEmpty()
        )
        assertEquals(
            "PIN: Configured · Biometrics: Not Enrolled",
            OnboardingValidation.securityReviewSummaryLine(pinOnly, BiometricHardwareStatus.NOT_ENROLLED)
        )

        // 4. READY (enrolled biometrics)
        val missingReady = OnboardingValidation.missingRequirementsForCompletion(
            profile = validProfile,
            termsAccepted = true,
            privacyAccepted = true,
            security = pinOnly,
            biometricStatus = BiometricHardwareStatus.READY
        )
        assertEquals(1, missingReady.size)
        assertEquals(2, missingReady.first().targetStep)
        assertEquals("Security", missingReady.first().sectionTitle)

        val acked = security.acknowledgeBiometricFallback(true)
        assertTrue(
            OnboardingValidation.missingRequirementsForCompletion(
                profile = validProfile,
                termsAccepted = true,
                privacyAccepted = true,
                security = acked,
                biometricStatus = BiometricHardwareStatus.READY
            ).isEmpty()
        )
        assertEquals(
            "PIN: Configured · Biometrics: Skipped (PIN fallback)",
            OnboardingValidation.securityReviewSummaryLine(acked, BiometricHardwareStatus.READY)
        )

        val bioEnabled = security.setBiometricEnabled(true)
        assertEquals(
            "PIN: Configured · Biometrics: Enabled",
            OnboardingValidation.securityReviewSummaryLine(bioEnabled, BiometricHardwareStatus.READY)
        )
        // If user later removes enrolled fingerprint, summary reports real status with PIN fallback
        assertEquals(
            "PIN: Configured · Biometrics: Not Enrolled (PIN fallback)",
            OnboardingValidation.securityReviewSummaryLine(bioEnabled, BiometricHardwareStatus.NOT_ENROLLED)
        )
        assertEquals(
            "PIN: Configured · Biometrics: Unavailable (PIN fallback)",
            OnboardingValidation.securityReviewSummaryLine(bioEnabled, BiometricHardwareStatus.UNSUPPORTED)
        )
        // PIN unlock still works regardless of biometric state
        assertTrue(security.verifyPin("4829").first)

        // 5. Missing required fields identify each section and Edit target step accurately
        security.resetSecurityCredentials()
        val allMissing = OnboardingValidation.missingRequirementsForCompletion(
            profile = ClassProfile(),
            termsAccepted = false,
            privacyAccepted = true,
            security = security.loadState(),
            biometricStatus = BiometricHardwareStatus.UNSUPPORTED
        )
        assertEquals(listOf(0, 1, 2), allMissing.map { it.targetStep })
        assertEquals(listOf("Policies", "Academic Details", "Security"), allMissing.map { it.sectionTitle })

        // Returning user without biometrics routes to APP_LOCK and unlocks with PIN
        assertNull(security.setPin("739204", "739204", expectedLength = 6))
        val sixPinState = security.loadState()
        assertEquals(
            AppEntryStage.APP_LOCK,
            EntryFlowRouter.stageAfterAuth(
                onboardingCompleted = true,
                hasExistingLocalData = true,
                migrationConfirmed = true,
                security = sixPinState,
                biometricReadyOnDevice = false,
                sessionUnlockedInMemory = false
            )
        )
        assertTrue(security.verifyPin("739204").first)
    }

    @Test
    fun viewModelCompletesOnboardingWithoutBiometricsAndPreservesUserData() {
        val repo = AttendXRepository(app)
        repo.saveAllForRestore(
            PersistedData(
                profile = ClassProfile(repName = "Asha"),
                students = listOf(Student(id = "s1", name = "Ravi", rollNumber = "22CS01")),
                periods = listOf(Period(id = "p1", label = "P1", subject = "Maths", startMinutes = 540, endMinutes = 590)),
                sessions = listOf(
                    AttendanceSession(
                        dateIso = "2026-12-26",
                        periodId = "p1",
                        entries = mapOf("s1" to AttendanceStatus.PRESENT)
                    )
                )
            )
        )
        val vm = AttendXViewModel(app)
        val validProfile = ClassProfile(
            repName = "Asha",
            institution = "Nova College",
            department = "AI & DS",
            className = "AIDS102"
        )
        val acceptedPrefs = AppPreferences(termsAccepted = true, privacyAccepted = true)

        // Missing PIN blocks finalization
        assertFalse(vm.finalizeOnboarding(validProfile, acceptedPrefs, useDefaultTimetable = false))
        assertFalse(repo.loadAll().preferences.onboardingCompleted)

        // Configure 6-digit PIN; ensure test checks real hardware status reported by Robolectric
        assertNull(vm.setupPin("739204", "739204", expectedLength = 6))
        // On Robolectric environments that fake BIOMETRIC_SUCCESS (READY), verify that fallback rule is respected;
        // otherwise confirm completion succeeds directly with PIN alone.
        val bioStatus = vm.state.value.biometricStatus
        if (bioStatus == BiometricHardwareStatus.READY) {
            assertFalse(vm.finalizeOnboarding(validProfile, acceptedPrefs, useDefaultTimetable = false))
            vm.acknowledgeBiometricFallback(true)
        }
        val finalized = vm.finalizeOnboarding(validProfile, acceptedPrefs, useDefaultTimetable = false)
        assertTrue("Expected finalization to succeed (bio=$bioStatus, msg=${vm.state.value.snackbarMessage})", finalized)
        val afterFinalize = repo.loadAll()
        assertTrue(afterFinalize.preferences.onboardingCompleted)
        assertEquals(6, afterFinalize.preferences.onboardingStepIndex)
        // Existing user records remain untouched
        assertEquals(1, afterFinalize.students.size)
        assertEquals(1, afterFinalize.periods.size)
        assertEquals(1, afterFinalize.sessions.size)
        assertEquals(AttendanceStatus.PRESENT, afterFinalize.sessions.first().entries["s1"])

        // Attempting to enable biometrics on unsupported hardware must NOT mark it enabled
        if (com.attendx.nova.data.LocalSecurityManager.checkStrongBiometric(app) != BiometricHardwareStatus.READY) {
            vm.setBiometricEnabled(true)
            assertFalse(vm.state.value.securityState.biometricEnabled)
        }

        // Entering Dashboard after Step 7 shows the one-time Post-Setup Intro first
        vm.completeOnboarding(validProfile, acceptedPrefs, useDefaultTimetable = false)
        assertEquals(AppEntryStage.POST_SETUP_INTRO, vm.state.value.entryStage)
        assertTrue(vm.state.value.preferences.postSetupIntroPending)
        assertFalse(vm.state.value.preferences.postSetupIntroCompleted)
        assertEquals(1, vm.state.value.students.size)
        assertEquals(1, vm.state.value.sessions.size)

        // Tapping Go (even twice) completes the intro once and opens Dashboard cleanly
        val activitiesBefore = vm.state.value.activities.count { it.title == "Completed setup" }
        vm.completePostSetupIntro()
        vm.completePostSetupIntro()
        assertEquals(AppEntryStage.DASHBOARD, vm.state.value.entryStage)
        val afterGo = repo.loadAll()
        assertFalse(afterGo.preferences.postSetupIntroPending)
        assertTrue(afterGo.preferences.postSetupIntroCompleted)
        assertEquals(1, vm.state.value.students.size)
        assertEquals(1, vm.state.value.sessions.size)
        val activitiesAfter = vm.state.value.activities.count { it.title == "Completed setup" }
        assertEquals(activitiesBefore + 1, activitiesAfter)
    }
}

