package com.attendx.nova

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.attendx.nova.data.AttendXRepository
import com.attendx.nova.data.AutoLogoutOption
import com.attendx.nova.data.BackNavigationResult
import com.attendx.nova.data.BackupReminderFrequency
import com.attendx.nova.data.CompanionStyle
import com.attendx.nova.data.HapticPattern
import com.attendx.nova.data.NavigationHelper
import com.attendx.nova.data.NotificationCapabilityState
import com.attendx.nova.data.NotificationStateResolver
import com.attendx.nova.data.ProfileValidation
import com.attendx.nova.data.ShakeAction
import com.attendx.nova.data.ShakeDetectorMath
import com.attendx.nova.data.StorageCalculator
import com.attendx.nova.data.orEmDash
import com.attendx.nova.model.AppDestination
import com.attendx.nova.model.AppPreferences
import com.attendx.nova.model.BackupHistoryEntry
import com.attendx.nova.model.ClassProfile
import com.attendx.nova.model.SecondaryRoute
import com.attendx.nova.model.Student
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SettingsAreaTest {

    private fun newRepo(name: String): AttendXRepository {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ctx.getSharedPreferences("prefs_$name", Context.MODE_PRIVATE).apply { edit().clear().commit() }
        val legacy = ctx.getSharedPreferences("legacy_$name", Context.MODE_PRIVATE).apply { edit().clear().commit() }
        return AttendXRepository(ctx, prefs, legacy)
    }

    @Test
    fun preferences_roundTripAllNewFieldsAndPreserveLegacyDefaults() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ctx.getSharedPreferences("prefs_legacy_test", Context.MODE_PRIVATE)
        prefs.edit().clear().putString(
            "preferences",
            """{"themeModeName":"AMOLED","accentName":"PINK","animationModeName":"HIGH","soundEnabled":false}"""
        ).commit()
        val legacyRepo = AttendXRepository(
            ctx,
            prefs,
            ctx.getSharedPreferences("legacy_empty_1", Context.MODE_PRIVATE)
        )
        val migrated = legacyRepo.loadAll().preferences
        assertEquals("AMOLED", migrated.themeModeName)
        assertEquals("PINK", migrated.accentName)
        assertEquals("HIGH", migrated.animationModeName)
        assertFalse(migrated.soundEnabled)
        assertTrue(migrated.animatedIconsEnabled)
        assertEquals("ALEX", migrated.aiCompanionId)
        assertEquals("NEVER", migrated.backupReminderFrequency)
        assertFalse(migrated.shakeGestureEnabled)

        val repo = newRepo("roundtrip")
        val custom = AppPreferences(
            themeModeName = "LIGHT",
            accentName = "TEAL",
            animationModeName = "OFF",
            dynamicThemeEnabled = true,
            animatedIconsEnabled = false,
            soundVolume = 0.45f,
            hapticIntensity = 0.9f,
            hapticPattern = HapticPattern.DOUBLE.id,
            ttsSpeed = 1.35f,
            ttsVolume = 0.6f,
            ttsGreetingEnabled = true,
            pushNotificationsEnabled = true,
            lowAttendanceAlertEnabled = false,
            periodReminderEnabled = true,
            shakeGestureEnabled = true,
            shakeSensitivity = 0.8f,
            shakeAction = ShakeAction.OPEN_SCHEDULE.id,
            shakeBaselineOffset = 0.05f,
            aiCompanionId = CompanionStyle.CYPHER.id,
            backupReminderFrequency = BackupReminderFrequency.WEEKLY.id,
            autoLogoutTimeout = AutoLogoutOption.M15.id
        )
        repo.savePreferences(custom)
        val reloaded = repo.loadAll().preferences
        assertEquals("LIGHT", reloaded.themeModeName)
        assertTrue(reloaded.dynamicThemeEnabled)
        assertFalse(reloaded.animatedIconsEnabled)
        assertEquals(0.45f, reloaded.soundVolume, 0.001f)
        assertEquals(0.9f, reloaded.hapticIntensity, 0.001f)
        assertEquals("DOUBLE", reloaded.hapticPattern)
        assertEquals(1.35f, reloaded.ttsSpeed, 0.001f)
        assertEquals(0.6f, reloaded.ttsVolume, 0.001f)
        assertTrue(reloaded.ttsGreetingEnabled)
        assertTrue(reloaded.pushNotificationsEnabled)
        assertFalse(reloaded.lowAttendanceAlertEnabled)
        assertTrue(reloaded.periodReminderEnabled)
        assertTrue(reloaded.shakeGestureEnabled)
        assertEquals(0.8f, reloaded.shakeSensitivity, 0.001f)
        assertEquals("OPEN_SCHEDULE", reloaded.shakeAction)
        assertEquals(0.05f, reloaded.shakeBaselineOffset, 0.001f)
        assertEquals("CYPHER", reloaded.aiCompanionId)
        assertEquals("WEEKLY", reloaded.backupReminderFrequency)
        assertEquals("15m", reloaded.autoLogoutTimeout)
    }

    @Test
    fun companionStyles_noneDisablesAssistantAndUnknownFallsBackToAlex() {
        assertEquals(CompanionStyle.ALEX, CompanionStyle.fromId("unknown"))
        assertEquals(CompanionStyle.ARIA, CompanionStyle.fromId("aria"))
        assertEquals(CompanionStyle.DOT, CompanionStyle.fromId("DOT"))
        assertFalse(CompanionStyle.NONE.isEnabled)
        assertTrue(CompanionStyle.ALEX.isEnabled)
    }

    @Test
    fun backupReminder_andHistory_behaveHonestlyWithEmptyLoginHistory() {
        val now = 10_000_000_000L
        assertFalse(BackupReminderFrequency.NEVER.isDue(0L, now))
        assertTrue(BackupReminderFrequency.DAILY.isDue(0L, now))
        assertFalse(BackupReminderFrequency.DAILY.isDue(now - 1_000L, now))
        assertTrue(BackupReminderFrequency.DAILY.isDue(now - 25L * 3600L * 1000L, now))
        assertTrue(BackupReminderFrequency.WEEKLY.isDue(now - 8L * 86400L * 1000L, now))
        assertTrue(BackupReminderFrequency.MONTHLY.isDue(now - 31L * 86400L * 1000L, now))

        val repo = newRepo("history")
        assertTrue(repo.loadAll().loginHistory.isEmpty())
        assertTrue(repo.loadAll().backupHistory.isEmpty())

        repo.saveBackupHistory(
            listOf(
                BackupHistoryEntry(
                    id = "b1",
                    action = "BACKUP",
                    format = "JSON",
                    studentsCount = 42,
                    sessionsCount = 10,
                    sizeBytes = 2048L,
                    timestampMs = now
                )
            )
        )
        val loaded = repo.loadAll()
        assertEquals(1, loaded.backupHistory.size)
        assertEquals(42, loaded.backupHistory.first().studentsCount)
        assertTrue("Login history must never fabricate entries", loaded.loginHistory.isEmpty())
    }

    @Test
    fun notificationStateResolver_distinguishesPermissionDeniedDisabledAndEnabled() {
        assertEquals(
            NotificationCapabilityState.PERMISSION_DENIED,
            NotificationStateResolver.resolve(
                userEnabled = true,
                systemNotificationsEnabled = false,
                requiresRuntimePermission = true,
                runtimePermissionGranted = false
            )
        )
        assertEquals(
            NotificationCapabilityState.DISABLED,
            NotificationStateResolver.resolve(
                userEnabled = false,
                systemNotificationsEnabled = true,
                requiresRuntimePermission = true,
                runtimePermissionGranted = true
            )
        )
        assertEquals(
            NotificationCapabilityState.ENABLED,
            NotificationStateResolver.resolve(
                userEnabled = true,
                systemNotificationsEnabled = true,
                requiresRuntimePermission = true,
                runtimePermissionGranted = true
            )
        )
    }

    @Test
    fun storageCalculator_measuresRealBytesAndOnlyClearsScopedExportCache() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val cacheRoot = File(ctx.cacheDir, "storage_test_root").apply { deleteRecursively(); mkdirs() }
        val exportDir = File(cacheRoot, "exports").apply { mkdirs() }
        val outsideFile = File(ctx.filesDir, "keep_me_test.txt").apply { writeText("student_safe") }
        val tempPdf = File(exportDir, "report.pdf").apply { writeBytes(ByteArray(1200)) }

        try {
            val breakdown = StorageCalculator.buildBreakdown(
                studentsJson = """[{"name":"Test"}]""",
                sessionsJson = """[{"dateIso":"2026-01-01"}]""",
                profileJson = """{"repName":"Rep"}""",
                preferencesJson = """{}""",
                facultyJson = null,
                periodsJson = null,
                holidaysJson = null,
                activitiesJson = null,
                backupHistoryJson = null,
                loginHistoryJson = null,
                avatarFile = outsideFile,
                exportCacheDir = exportDir
            )
            assertEquals(1200L, breakdown.exportCacheBytes)
            assertEquals(1, breakdown.exportCacheFileCount)
            assertTrue(breakdown.totalBytes > 1200L)
            assertEquals("1.2 KB", StorageCalculator.formatByteSize(1200L))

            // Refuses to clear outside cacheRoot
            val refused = StorageCalculator.clearExportCacheSafely(ctx.filesDir, cacheRoot)
            assertEquals(0L, refused)
            assertTrue(outsideFile.exists())

            // Clears strictly inside cacheRoot/exports
            val freed = StorageCalculator.clearExportCacheSafely(exportDir, cacheRoot)
            assertEquals(1200L, freed)
            assertFalse(tempPdf.exists())
            assertTrue(outsideFile.exists())
        } finally {
            cacheRoot.deleteRecursively()
            outsideFile.delete()
        }
    }

    @Test
    fun shakeDetectorMath_respectsCalibrationSensitivityAndCooldown() {
        val restDelta = ShakeDetectorMath.magnitudeDeltaG(0f, ShakeDetectorMath.GRAVITY_MS2, 0f)
        assertTrue(restDelta < 0.05f)

        val calibratedDelta = ShakeDetectorMath.magnitudeDeltaG(0f, ShakeDetectorMath.GRAVITY_MS2 * 1.1f, 0f, baselineOffsetG = 0.1f)
        assertTrue(calibratedDelta < 0.05f)

        assertTrue(ShakeDetectorMath.thresholdGForSensitivity(1f) < ShakeDetectorMath.thresholdGForSensitivity(0f))
        assertTrue(ShakeDetectorMath.shouldTrigger(deltaG = 1.8f, sensitivity = 0.7f, lastTriggerMs = 0L, nowMs = 5_000L))
        assertFalse(ShakeDetectorMath.shouldTrigger(deltaG = 1.8f, sensitivity = 0.7f, lastTriggerMs = 4_500L, nowMs = 5_000L))
        assertFalse(ShakeDetectorMath.shouldTrigger(deltaG = 0.4f, sensitivity = 0.5f, lastTriggerMs = 0L, nowMs = 5_000L))
    }

    @Test
    fun navigationAndAccountFormatting_coverAllSettingsSubpagesAndAcademicYears() {
        val settingsRoutes = listOf(
            SecondaryRoute.SETTINGS_ACCOUNT,
            SecondaryRoute.SETTINGS_SECURITY,
            SecondaryRoute.SETTINGS_APPEARANCE,
            SecondaryRoute.SETTINGS_NOTIFICATIONS,
            SecondaryRoute.SETTINGS_AI_COMPANION,
            SecondaryRoute.SETTINGS_DATA_BACKUP,
            SecondaryRoute.SETTINGS_STORAGE,
            SecondaryRoute.SETTINGS_ABOUT
        )
        settingsRoutes.forEach { route ->
            assertTrue(
                "Settings tab must stay highlighted on $route",
                NavigationHelper.isSettingsDestinationHighlighted(AppDestination.SETTINGS, route)
            )
            assertFalse(
                "More tab must not highlight on $route",
                NavigationHelper.isMoreDestinationHighlighted(AppDestination.SETTINGS, route)
            )
            assertEquals(
                BackNavigationResult.CLOSE_SECONDARY,
                NavigationHelper.resolveBackNavigation(AppDestination.SETTINGS, route)
            )
        }
        assertEquals("—", "   ".orEmDash())
        assertEquals("AIDS102", "AIDS102".orEmDash())
        assertEquals(2028, ProfileValidation.suggestEndYear(2025, 3))
        assertEquals(2029, ProfileValidation.suggestEndYear(2025, 4))
        assertEquals(2030, ProfileValidation.suggestEndYear(2025, 5))
    }

    @Test
    fun accountProfile_migrationAndReloadPreservesAllFieldsWithoutLosingData() {
        val repo = newRepo("profile_reload")
        val stu = Student(id = "s1", name = "Student A", rollNumber = "R01")
        repo.saveStudents(listOf(stu))
        val profile = ClassProfile(
            repName = "Rep One",
            repEmail = "rep@example.edu",
            phone = "+91 9876543210",
            institution = "Example Tech",
            department = "AI & DS",
            branch = "B.Tech",
            semester = "Semester 4",
            year = "2nd Year",
            className = "AIDS102",
            academicYearStart = 2025,
            academicYearEnd = 2029,
            tutorName = "Dr. Tutor",
            tutorPhone = "+91 9123456780",
            tutorEmail = "tutor@example.edu"
        )
        repo.saveProfile(profile)
        val loaded = repo.loadAll()
        assertEquals(1, loaded.students.size)
        assertEquals("AIDS102", loaded.profile.className)
        assertEquals("2025–2029", loaded.profile.academicYearLabel)
        assertEquals("2nd Year", loaded.profile.year)
        assertEquals("tutor@example.edu", loaded.profile.tutorEmail)
    }
}
