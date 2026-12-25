package com.attendx.nova

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.attendx.nova.data.AttendXRepository
import com.attendx.nova.data.BackNavigationResult
import com.attendx.nova.data.BackupCodec
import com.attendx.nova.data.FacultyDistributionCalculator
import com.attendx.nova.data.FacultyLinkSync
import com.attendx.nova.data.NavigationHelper
import com.attendx.nova.data.PeriodPalette
import com.attendx.nova.data.PersistedData
import com.attendx.nova.model.AppDestination
import com.attendx.nova.model.AppPreferences
import com.attendx.nova.model.ClassProfile
import com.attendx.nova.model.Faculty
import com.attendx.nova.model.Period
import com.attendx.nova.model.SecondaryRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Tests for Navigation ("More" pill), Schedule (period color palette, faculty linkage,
 * migration, backup/restore), and Reports (Faculty Distribution pie chart calculations).
 * Uses strictly anonymized sample fixtures.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NavigationScheduleReportsTest {

    @Test
    fun moreNavigation_highlightsMoreForChildRoutesAndPreservesBackStack() {
        assertEquals(
            listOf(
                AppDestination.HOME,
                AppDestination.MARK,
                AppDestination.SCHEDULE,
                AppDestination.MORE,
                AppDestination.SETTINGS
            ),
            AppDestination.entries
        )

        assertTrue(NavigationHelper.isMoreDestinationHighlighted(AppDestination.MORE, SecondaryRoute.NONE))
        assertTrue(NavigationHelper.isMoreDestinationHighlighted(AppDestination.MORE, SecondaryRoute.STUDENTS))
        assertTrue(NavigationHelper.isMoreDestinationHighlighted(AppDestination.MORE, SecondaryRoute.FACULTY))
        assertTrue(NavigationHelper.isMoreDestinationHighlighted(AppDestination.MORE, SecondaryRoute.REPORTS))
        // Even if opened from Home Quick Actions, More highlights while viewing Students/Faculty/Reports
        assertTrue(NavigationHelper.isMoreDestinationHighlighted(AppDestination.HOME, SecondaryRoute.STUDENTS))
        assertFalse(NavigationHelper.isMoreDestinationHighlighted(AppDestination.HOME, SecondaryRoute.NONE))
        assertFalse(NavigationHelper.isMoreDestinationHighlighted(AppDestination.MARK, SecondaryRoute.NONE))
        assertFalse(NavigationHelper.isMoreDestinationHighlighted(AppDestination.SCHEDULE, SecondaryRoute.NONE))

        // Back stack behavior: secondary closes back to parent tab (More/Home); non-Home returns to Home; Home exits
        assertEquals(
            BackNavigationResult.CLOSE_SECONDARY,
            NavigationHelper.resolveBackNavigation(AppDestination.MORE, SecondaryRoute.REPORTS)
        )
        assertEquals(
            BackNavigationResult.CLOSE_SECONDARY,
            NavigationHelper.resolveBackNavigation(AppDestination.MORE, SecondaryRoute.STUDENTS)
        )
        assertEquals(
            BackNavigationResult.CLOSE_SECONDARY,
            NavigationHelper.resolveBackNavigation(AppDestination.MORE, SecondaryRoute.FACULTY)
        )
        assertEquals(
            BackNavigationResult.RETURN_TO_HOME,
            NavigationHelper.resolveBackNavigation(AppDestination.MORE, SecondaryRoute.NONE)
        )
        assertEquals(
            BackNavigationResult.EXIT_APP,
            NavigationHelper.resolveBackNavigation(AppDestination.HOME, SecondaryRoute.NONE)
        )
    }

    @Test
    fun periodPalette_normalizesLegacyAndInvalidHexValues() {
        assertEquals(PeriodPalette.DEFAULT_HEX, PeriodPalette.normalizeHex(""))
        assertEquals(PeriodPalette.DEFAULT_HEX, PeriodPalette.normalizeHex(null))
        assertEquals(PeriodPalette.DEFAULT_HEX, PeriodPalette.normalizeHex("not-a-color"))
        assertEquals("#10B981", PeriodPalette.normalizeHex(" #10b981 "))
        assertEquals("Emerald", PeriodPalette.optionFor("#10b981").label)
        assertEquals(0xFF10B981L, PeriodPalette.toArgbLong("#10B981"))
    }

    @Test
    fun facultyLinkSync_renamesLinkedPeriodsAndPreservesDataOnDelete() {
        val initialPeriods = listOf(
            Period(id = "p1", dayOfWeek = 1, label = "P1", subject = "Subject A", facultyId = "f1", facultyName = "Faculty One", colorHex = "#06B6D4", startMinutes = 540, endMinutes = 590),
            Period(id = "p2", dayOfWeek = 1, label = "P2", subject = "Subject B", facultyId = "f2", facultyName = "Faculty Two", colorHex = "#10B981", startMinutes = 590, endMinutes = 640),
            Period(id = "p3", dayOfWeek = 2, label = "P3", subject = "Subject C", facultyId = "", facultyName = "Manual Guest", colorHex = "#F59E0B", startMinutes = 540, endMinutes = 590)
        )

        val renamed = Faculty(id = "f1", name = "Faculty One Updated")
        val afterRename = FacultyLinkSync.syncOnFacultyUpdated(initialPeriods, renamed)
        assertEquals(1, afterRename.affectedCount)
        assertEquals("Faculty One Updated", afterRename.periods.first { it.id == "p1" }.facultyName)
        assertEquals("f1", afterRename.periods.first { it.id == "p1" }.facultyId)
        assertEquals("#06B6D4", afterRename.periods.first { it.id == "p1" }.colorHex)
        assertEquals("Manual Guest", afterRename.periods.first { it.id == "p3" }.facultyName)

        // Delete unlinks facultyId while keeping the historical name and period completely intact
        val afterDelete = FacultyLinkSync.unlinkOnFacultyDeleted(afterRename.periods, "f1")
        assertEquals(1, afterDelete.affectedCount)
        assertEquals(3, afterDelete.periods.size)
        val p1 = afterDelete.periods.first { it.id == "p1" }
        assertEquals("", p1.facultyId)
        assertEquals("Faculty One Updated", p1.facultyName)
        assertEquals("Subject A", p1.subject)
        assertEquals("f2", afterDelete.periods.first { it.id == "p2" }.facultyId)
    }

    @Test
    fun repositoryAndBackup_migrateLegacyPeriodsAndRoundTripNewFields() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("test_period_migration_v2", Context.MODE_PRIVATE).apply { edit().clear().commit() }
        val legacy = context.getSharedPreferences("test_period_legacy", Context.MODE_PRIVATE).apply { edit().clear().commit() }

        // Seed an old-format period JSON lacking facultyId and colorHex
        val oldPeriodJson = """
            [
              {"id":"old_1","dayOfWeek":1,"label":"P1","subject":"Old Subject","code":"CS1","facultyName":"Legacy Faculty","room":"R1","startMinutes":540,"endMinutes":590,"isBreak":false}
            ]
        """.trimIndent()
        prefs.edit().putString("periods", oldPeriodJson).commit()

        val repo = AttendXRepository(context, prefs = prefs, legacyPrefs = legacy)
        val migrated = repo.loadAll()
        assertEquals(1, migrated.periods.size)
        assertEquals("", migrated.periods[0].facultyId)
        assertEquals(PeriodPalette.DEFAULT_HEX, migrated.periods[0].colorHex)
        assertEquals("Legacy Faculty", migrated.periods[0].facultyName)

        // Save new fields and confirm round-trip via repository AND BackupCodec
        val newPeriods = listOf(
            Period(id = "np1", dayOfWeek = 1, label = "P1", subject = "Data Structures", code = "CS201", facultyName = "Faculty Alpha", facultyId = "fac_1", room = "L1", colorHex = "#10B981", startMinutes = 540, endMinutes = 590)
        )
        repo.savePeriods(newPeriods)
        val reloaded = repo.loadAll().periods.single()
        assertEquals("fac_1", reloaded.facultyId)
        assertEquals("#10B981", reloaded.colorHex)

        val backupJson = BackupCodec.buildBackupJson(
            PersistedData(
                profile = ClassProfile(),
                preferences = AppPreferences(),
                faculty = listOf(Faculty(id = "fac_1", name = "Faculty Alpha", department = "CS", staffCode = "ST01")),
                periods = newPeriods
            )
        )
        val parsed = BackupCodec.parseBackupJson(backupJson, ClassProfile(), AppPreferences(), emptyList()).getOrThrow()
        assertEquals("fac_1", parsed.periods.single().facultyId)
        assertEquals("#10B981", parsed.periods.single().colorHex)

        // Legacy backup JSON without colorHex/facultyId also migrates cleanly
        val legacyBackupJson = """
            {"app":"AttendX Nova","schemaVersion":2,"periods":[{"id":"lb1","dayOfWeek":2,"label":"P2","subject":"Math","facultyName":"Faculty Beta","startMinutes":600,"endMinutes":650,"isBreak":false}]}
        """.trimIndent()
        val parsedLegacy = BackupCodec.parseBackupJson(legacyBackupJson, ClassProfile(), AppPreferences(), emptyList()).getOrThrow()
        assertEquals("", parsedLegacy.periods.single().facultyId)
        assertEquals(PeriodPalette.DEFAULT_HEX, parsedLegacy.periods.single().colorHex)
    }

    @Test
    fun facultyDistribution_handlesEmptySingleManyRoundingAndUnassigned() {
        // Empty timetable / only breaks / only unassigned -> zero total, empty slices (no fake chart)
        val emptyRes = FacultyDistributionCalculator.compute(
            periods = listOf(
                Period(id = "b1", dayOfWeek = 1, label = "BRK", subject = "Break", startMinutes = 600, endMinutes = 615, isBreak = true),
                Period(id = "u1", dayOfWeek = 1, label = "P1", subject = "Free Hour", startMinutes = 540, endMinutes = 590)
            ),
            facultyDirectory = emptyList()
        )
        assertEquals(0, emptyRes.totalAssignedPeriods)
        assertEquals(1, emptyRes.unassignedPeriodCount)
        assertTrue(emptyRes.slices.isEmpty())

        // Single faculty member -> exact 100%
        val singleRes = FacultyDistributionCalculator.compute(
            periods = listOf(
                Period(id = "p1", dayOfWeek = 1, label = "P1", subject = "S1", facultyId = "f1", facultyName = "Faculty Alpha", startMinutes = 540, endMinutes = 590),
                Period(id = "p2", dayOfWeek = 2, label = "P2", subject = "S1", facultyId = "f1", facultyName = "Faculty Alpha", startMinutes = 540, endMinutes = 590)
            ),
            facultyDirectory = listOf(Faculty(id = "f1", name = "Faculty Alpha", department = "Dept A"))
        )
        assertEquals(2, singleRes.totalAssignedPeriods)
        assertEquals(1, singleRes.slices.size)
        assertEquals(100, singleRes.slices.single().roundedPercent)

        // Three equal faculty members (1, 1, 1) -> largest-remainder rounding sums to exactly 100% (34, 33, 33)
        // Also verifies same colorHex gets deduplicated into distinct palette colors for readability
        val facDir = listOf(
            Faculty(id = "f1", name = "Faculty A", staffCode = "S1"),
            Faculty(id = "f2", name = "Faculty B", staffCode = "S2"),
            Faculty(id = "f3", name = "Faculty C", staffCode = "S3")
        )
        val equalRes = FacultyDistributionCalculator.compute(
            periods = listOf(
                Period(id = "p1", dayOfWeek = 1, label = "P1", subject = "S1", facultyId = "f1", facultyName = "Old Name A", colorHex = "#8B5CF6", startMinutes = 540, endMinutes = 590),
                Period(id = "p2", dayOfWeek = 1, label = "P2", subject = "S2", facultyId = "f2", facultyName = "Faculty B", colorHex = "#8B5CF6", startMinutes = 590, endMinutes = 640),
                Period(id = "p3", dayOfWeek = 1, label = "P3", subject = "S3", facultyId = "f3", facultyName = "Faculty C", colorHex = "#8B5CF6", startMinutes = 640, endMinutes = 690),
                Period(id = "p4", dayOfWeek = 1, label = "P4", subject = "Unassigned", facultyId = "", facultyName = "", startMinutes = 690, endMinutes = 740)
            ),
            facultyDirectory = facDir
        )
        assertEquals(3, equalRes.totalAssignedPeriods)
        assertEquals(1, equalRes.unassignedPeriodCount)
        assertEquals(100, equalRes.slices.sumOf { it.roundedPercent })
        // Linked faculty uses current directory name ("Faculty A" instead of stale "Old Name A")
        assertTrue(equalRes.slices.any { it.facultyName == "Faculty A" && it.isLinkedToDirectory })
        // Distinct colors assigned across all 3 slices
        assertEquals(3, equalRes.slices.map { it.colorHex }.toSet().size)
    }
}
