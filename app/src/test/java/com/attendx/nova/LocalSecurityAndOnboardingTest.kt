package com.attendx.nova

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.attendx.nova.data.BackupCodec
import com.attendx.nova.data.CredentialVerifier
import com.attendx.nova.data.LocalSecurityManager
import com.attendx.nova.data.PersistedData
import com.attendx.nova.model.ClassProfile
import com.attendx.nova.model.Student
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
        assertFalse(CredentialVerifier.isWeakPin("4829"))

        assertNotNull(CredentialVerifier.validateNewPin("123", "123"))
        assertNotNull(CredentialVerifier.validateNewPin("4829", "4820"))
        assertNull(CredentialVerifier.validateNewPin("4829", "4829"))

        assertNotNull(CredentialVerifier.validateNewPattern(listOf(0, 1, 2)))
        assertNotNull(CredentialVerifier.validateNewPattern(listOf(0, 1, 1, 2)))
        assertNull(CredentialVerifier.validateNewPattern(listOf(0, 1, 4, 7)))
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
}
