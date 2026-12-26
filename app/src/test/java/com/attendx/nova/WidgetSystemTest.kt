package com.attendx.nova

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.attendx.nova.data.ScheduleDayStatus
import com.attendx.nova.model.AppPreferences
import com.attendx.nova.model.AttendanceSession
import com.attendx.nova.model.AttendanceStatus
import com.attendx.nova.model.Holiday
import com.attendx.nova.model.HolidayType
import com.attendx.nova.model.Period
import com.attendx.nova.ui.theme.ThemeMode
import com.attendx.nova.widget.QuickMarkStatus
import com.attendx.nova.widget.WidgetChartBitmaps
import com.attendx.nova.widget.WidgetDataSnapshot
import com.attendx.nova.widget.WidgetDeepLinkRoute
import com.attendx.nova.widget.WidgetDeepLinks
import com.attendx.nova.widget.WidgetGlobalSettings
import com.attendx.nova.widget.WidgetInstanceConfig
import com.attendx.nova.widget.WidgetKind
import com.attendx.nova.widget.WidgetPalette
import com.attendx.nova.widget.WidgetPreferencesStore
import com.attendx.nova.widget.WidgetSizeTier
import com.attendx.nova.widget.WidgetSnapshotBuilder
import com.attendx.nova.widget.WidgetThemeMode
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
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WidgetSystemTest {

    private lateinit var context: Context
    private val monday = LocalDate.of(2026, 12, 21) // Monday
    private val zoneId: ZoneId = ZoneId.of("UTC")

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(WidgetPreferencesStore.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    // -----------------------------------------------------------------------
    // 1. Responsive sizes & resizing boundaries
    // -----------------------------------------------------------------------

    @Test
    fun `size tiers classify all 5 responsive widget sizes and resize bounds`() {
        assertEquals(WidgetSizeTier.SMALL_1X1, WidgetSizeTier.classify(56f, 56f))
        assertEquals(WidgetSizeTier.SMALL_1X1, WidgetSizeTier.classify(90f, 100f))
        assertEquals(WidgetSizeTier.MEDIUM_2X2, WidgetSizeTier.classify(130f, 130f))
        assertEquals(WidgetSizeTier.MEDIUM_2X2, WidgetSizeTier.classify(180f, 180f))
        assertEquals(WidgetSizeTier.WIDE_4X1, WidgetSizeTier.classify(250f, 64f))
        assertEquals(WidgetSizeTier.WIDE_4X1, WidgetSizeTier.classify(220f, 95f))
        assertEquals(WidgetSizeTier.WIDE_4X1, WidgetSizeTier.classify(140f, 70f))
        assertEquals(WidgetSizeTier.LARGE_4X2, WidgetSizeTier.classify(250f, 136f))
        assertEquals(WidgetSizeTier.LARGE_4X2, WidgetSizeTier.classify(240f, 200f))
        assertEquals(WidgetSizeTier.XLARGE_4X4, WidgetSizeTier.classify(250f, 260f))
        assertEquals(WidgetSizeTier.XLARGE_4X4, WidgetSizeTier.classify(320f, 340f))
        assertEquals(5, WidgetSizeTier.RESPONSIVE_BUCKETS.size)
        assertEquals(8, WidgetKind.entries.size)
    }

    // -----------------------------------------------------------------------
    // 2. Theme resolution
    // -----------------------------------------------------------------------

    @Test
    fun `widget themes resolve properly and expose distinct palettes`() {
        assertEquals(ThemeMode.LIGHT, WidgetThemeMode.FOLLOW_APP.resolve(ThemeMode.LIGHT))
        assertEquals(ThemeMode.DARK, WidgetThemeMode.FOLLOW_APP.resolve(ThemeMode.DARK))
        assertEquals(ThemeMode.AMOLED, WidgetThemeMode.FOLLOW_APP.resolve(ThemeMode.AMOLED))
        assertEquals(ThemeMode.DARK, WidgetThemeMode.DARK.resolve(ThemeMode.LIGHT))
        assertEquals(ThemeMode.LIGHT, WidgetThemeMode.LIGHT.resolve(ThemeMode.DARK))
        assertEquals(ThemeMode.AMOLED, WidgetThemeMode.AMOLED.resolve(ThemeMode.DARK))

        val dark = WidgetPalette.forTheme(ThemeMode.DARK)
        val light = WidgetPalette.forTheme(ThemeMode.LIGHT)
        val amoled = WidgetPalette.forTheme(ThemeMode.AMOLED)
        assertNotEquals(dark.backgroundArgb, light.backgroundArgb)
        assertNotEquals(dark.backgroundArgb, amoled.backgroundArgb)
        assertEquals(Color.BLACK, amoled.backgroundArgb)
        assertEquals(WidgetThemeMode.FOLLOW_APP, WidgetThemeMode.fromName("UNKNOWN_MODE"))
    }

    // -----------------------------------------------------------------------
    // 3. Empty data state
    // -----------------------------------------------------------------------

    @Test
    fun `empty workspace produces safe empty snapshot with no roster and no timetable`() {
        val snap = WidgetSnapshotBuilder.build(
            rosterCount = 0,
            periods = emptyList(),
            holidays = emptyList(),
            sessions = emptyList(),
            preferences = AppPreferences(),
            isPinConfigured = false,
            isSessionUnlocked = true,
            date = monday,
            time = LocalTime.of(10, 0),
            zoneId = zoneId
        )

        assertNull(snap.livePercentage)
        assertEquals(0, snap.livePresent)
        assertEquals(0, snap.liveAbsent)
        assertEquals(0, snap.liveOnDuty)
        assertEquals(QuickMarkStatus.NO_ROSTER, snap.quickMarkStatus)
        assertEquals(ScheduleDayStatus.NO_TIMETABLE, snap.scheduleStatus)
        assertEquals(0, snap.currentStreak)
        assertEquals(0, snap.bestStreak)
        assertNull(snap.weeklyPercentage)
        assertNull(snap.monthlyPercentage)
        assertNull(snap.monthlyTrendDelta)
        assertEquals("—", WidgetSnapshotBuilder.formatPercent(snap.livePercentage))
        assertEquals("No data yet", WidgetSnapshotBuilder.resolveAttendanceStatusLabel(null, 75))
    }

    // -----------------------------------------------------------------------
    // 4. Attendance updates & Quick Mark status
    // -----------------------------------------------------------------------

    @Test
    fun `attendance calculations include present and on-duty and exclude unmarked`() {
        val periods = listOf(
            Period(
                id = "p1",
                dayOfWeek = DayOfWeek.MONDAY.value,
                label = "P1",
                subject = "Algorithms",
                facultyName = "Dr. Ada",
                startMinutes = 9 * 60,
                endMinutes = 10 * 60
            )
        )
        val savedSession = AttendanceSession(
            dateIso = monday.toString(),
            periodId = "p1",
            entries = mapOf(
                "s1" to AttendanceStatus.PRESENT,
                "s2" to AttendanceStatus.ON_DUTY,
                "s3" to AttendanceStatus.ABSENT,
                "s4" to AttendanceStatus.UNMARKED
            ),
            isLocked = false,
            savedAt = 1_700_000_000_000L
        )
        val snap = WidgetSnapshotBuilder.build(
            rosterCount = 4,
            periods = periods,
            holidays = emptyList(),
            sessions = listOf(savedSession),
            preferences = AppPreferences(lowAttendanceThreshold = 75),
            isPinConfigured = true,
            isSessionUnlocked = true,
            date = monday,
            time = LocalTime.of(9, 20),
            zoneId = zoneId
        )

        // (1 P + 1 OD) / 3 marked = 66.666%
        assertNotNull(snap.livePercentage)
        assertEquals(66.67f, snap.livePercentage!!, 0.2f)
        assertEquals(1, snap.livePresent)
        assertEquals(1, snap.liveAbsent)
        assertEquals(1, snap.liveOnDuty)
        assertEquals(3, snap.liveTotalMarked)
        assertEquals(QuickMarkStatus.SAVED, snap.quickMarkStatus)
        assertEquals("p1", snap.quickMarkTargetPeriodId)
        assertEquals("Needs Attention", WidgetSnapshotBuilder.resolveAttendanceStatusLabel(snap.livePercentage, 75))

        val lockedSnap = WidgetSnapshotBuilder.build(
            rosterCount = 4,
            periods = periods,
            holidays = emptyList(),
            sessions = listOf(savedSession.copy(isLocked = true)),
            preferences = AppPreferences(),
            isPinConfigured = true,
            isSessionUnlocked = true,
            date = monday,
            time = LocalTime.of(9, 20),
            zoneId = zoneId
        )
        assertEquals(QuickMarkStatus.LOCKED, lockedSnap.quickMarkStatus)

        val pendingSnap = WidgetSnapshotBuilder.build(
            rosterCount = 4,
            periods = periods,
            holidays = emptyList(),
            sessions = emptyList(),
            preferences = AppPreferences(),
            isPinConfigured = true,
            isSessionUnlocked = true,
            date = monday,
            time = LocalTime.of(9, 20),
            zoneId = zoneId
        )
        assertEquals(QuickMarkStatus.PENDING, pendingSnap.quickMarkStatus)
    }

    // -----------------------------------------------------------------------
    // 5. Timetable transitions & Classes Ended accuracy
    // -----------------------------------------------------------------------

    @Test
    fun `schedule transitions accurately cover before, in class, break, between, ended, holiday and break-only`() {
        val periods = listOf(
            Period(id = "p1", dayOfWeek = 1, label = "P1", subject = "Math", startMinutes = 540, endMinutes = 600),
            Period(id = "b1", dayOfWeek = 1, label = "Break", subject = "Short Break", startMinutes = 600, endMinutes = 615, isBreak = true),
            Period(id = "p2", dayOfWeek = 1, label = "P2", subject = "Physics", startMinutes = 645, endMinutes = 705)
        )

        fun at(hour: Int, minute: Int, hols: List<Holiday> = emptyList(), list: List<Period> = periods) =
            WidgetSnapshotBuilder.build(
                rosterCount = 10,
                periods = list,
                holidays = hols,
                sessions = emptyList(),
                preferences = AppPreferences(),
                isPinConfigured = false,
                isSessionUnlocked = true,
                date = monday,
                time = LocalTime.of(hour, minute),
                zoneId = zoneId
            )

        assertEquals(ScheduleDayStatus.BEFORE_CLASS, at(8, 30).scheduleStatus)
        assertEquals(30, at(8, 30).minutesUntilNextClass)
        assertEquals(ScheduleDayStatus.IN_CLASS, at(9, 15).scheduleStatus)
        assertEquals("p1", at(9, 15).currentPeriod?.id)
        assertEquals(ScheduleDayStatus.BREAK, at(10, 5).scheduleStatus)
        assertEquals(ScheduleDayStatus.BETWEEN_CLASSES, at(10, 30).scheduleStatus)

        val ended = at(12, 0)
        assertEquals(ScheduleDayStatus.AFTER_CLASS, ended.scheduleStatus)
        assertEquals("Classes Ended", ended.classStatusShortLabel)
        // Must NEVER imply attendance was saved simply because classes ended
        assertEquals(QuickMarkStatus.PENDING, ended.quickMarkStatus)
        assertEquals(0, ended.quickMarkSavedCount)

        val holiday = at(9, 15, hols = listOf(Holiday(dateIso = monday.toString(), name = "Founders Day", type = HolidayType.CAMPUS)))
        assertEquals(ScheduleDayStatus.HOLIDAY, holiday.scheduleStatus)
        assertEquals(QuickMarkStatus.HOLIDAY, holiday.quickMarkStatus)
        assertEquals("Founders Day", holiday.holidayName)

        val breakOnly = at(10, 5, list = listOf(periods[1]))
        assertEquals(ScheduleDayStatus.NO_TIMETABLE, breakOnly.scheduleStatus)
    }

    // -----------------------------------------------------------------------
    // 6. Monthly trend delta & next transition scheduling
    // -----------------------------------------------------------------------

    @Test
    fun `monthly trend delta computes difference against previous month and null when missing`() {
        val currentMonthSession = AttendanceSession(
            dateIso = monday.toString(), // Dec 2026
            periodId = "daily",
            entries = mapOf("s1" to AttendanceStatus.PRESENT, "s2" to AttendanceStatus.PRESENT, "s3" to AttendanceStatus.PRESENT, "s4" to AttendanceStatus.ABSENT)
        )
        val prevMonthSession = AttendanceSession(
            dateIso = monday.minusMonths(1).withDayOfMonth(10).toString(), // Nov 2026
            periodId = "daily",
            entries = mapOf("s1" to AttendanceStatus.PRESENT, "s2" to AttendanceStatus.ABSENT)
        )

        val bothMonths = WidgetSnapshotBuilder.build(
            rosterCount = 4,
            periods = emptyList(),
            holidays = emptyList(),
            sessions = listOf(currentMonthSession, prevMonthSession),
            preferences = AppPreferences(),
            isPinConfigured = false,
            isSessionUnlocked = true,
            date = monday,
            time = LocalTime.of(10, 0),
            zoneId = zoneId
        )
        assertEquals(75f, bothMonths.monthlyPercentage!!, 0.1f)
        assertEquals(50f, bothMonths.previousMonthPercentage!!, 0.1f)
        assertEquals(25f, bothMonths.monthlyTrendDelta!!, 0.1f)

        val currentOnly = WidgetSnapshotBuilder.build(
            rosterCount = 4,
            periods = emptyList(),
            holidays = emptyList(),
            sessions = listOf(currentMonthSession),
            preferences = AppPreferences(),
            isPinConfigured = false,
            isSessionUnlocked = true,
            date = monday,
            time = LocalTime.of(10, 0),
            zoneId = zoneId
        )
        assertNull(currentOnly.monthlyTrendDelta)
    }

    @Test
    fun `nextTransitionEpochMs picks next period boundary or local midnight`() {
        val periods = listOf(
            Period(id = "p1", dayOfWeek = 1, label = "P1", subject = "Math", startMinutes = 540, endMinutes = 600)
        )
        val beforeStart = WidgetSnapshotBuilder.computeNextTransitionEpochMs(periods, ScheduleDayStatus.BEFORE_CLASS, monday, 500, zoneId)
        val expectedStart = LocalDateTime.of(monday, LocalTime.of(9, 0, 5)).atZone(zoneId).toInstant().toEpochMilli()
        assertEquals(expectedStart, beforeStart)

        val duringClass = WidgetSnapshotBuilder.computeNextTransitionEpochMs(periods, ScheduleDayStatus.IN_CLASS, monday, 550, zoneId)
        val expectedEnd = LocalDateTime.of(monday, LocalTime.of(10, 0, 5)).atZone(zoneId).toInstant().toEpochMilli()
        assertEquals(expectedEnd, duringClass)

        val afterClass = WidgetSnapshotBuilder.computeNextTransitionEpochMs(periods, ScheduleDayStatus.AFTER_CLASS, monday, 700, zoneId)
        val expectedMidnight = LocalDateTime.of(monday.plusDays(1), LocalTime.of(0, 1)).atZone(zoneId).toInstant().toEpochMilli()
        assertEquals(expectedMidnight, afterClass)

        val emptyDay = WidgetSnapshotBuilder.computeNextTransitionEpochMs(emptyList(), ScheduleDayStatus.NO_TIMETABLE, monday, 500, zoneId)
        assertEquals(expectedMidnight, emptyDay)
    }

    // -----------------------------------------------------------------------
    // 7. Privacy defaults, lock gating, and zero-PII contract
    // -----------------------------------------------------------------------

    @Test
    fun `privacy defaults mask locked widgets and hide faculty names without storing PII`() {
        val defaults = WidgetGlobalSettings()
        assertTrue(defaults.hideDetailsWhenLocked)
        assertFalse(defaults.showFacultyNames)

        val base = WidgetSnapshotBuilder.build(
            rosterCount = 5,
            periods = emptyList(),
            holidays = emptyList(),
            sessions = emptyList(),
            preferences = AppPreferences(),
            isPinConfigured = true,
            isSessionUnlocked = false,
            date = monday,
            time = LocalTime.of(10, 0),
            zoneId = zoneId
        )
        assertTrue(base.shouldMaskForLock(defaults))
        assertFalse(base.shouldMaskForLock(defaults.copy(hideDetailsWhenLocked = false)))
        assertFalse(base.copy(isSessionUnlocked = true).shouldMaskForLock(defaults))
        assertFalse(base.copy(isPinConfigured = false).shouldMaskForLock(defaults))

        // Verify snapshot exposes no student PII fields
        val fieldNames = WidgetDataSnapshot::class.java.declaredFields.map { it.name.lowercase() }
        assertFalse(fieldNames.any { it.contains("student") || it.contains("email") || it.contains("phone") || it.contains("password") || it.contains("pinhash") })
    }

    // -----------------------------------------------------------------------
    // 8. Independent per-instance overrides
    // -----------------------------------------------------------------------

    @Test
    fun `multiple widget instances support independent overrides and safe fallback`() {
        val store = WidgetPreferencesStore(context)
        val global = WidgetGlobalSettings(themeMode = WidgetThemeMode.DARK, showFacultyNames = false, hideDetailsWhenLocked = true)
        store.saveGlobalSettings(global)

        store.saveInstanceConfig(
            WidgetInstanceConfig(
                appWidgetId = 101,
                useCustomSettings = true,
                themeMode = WidgetThemeMode.AMOLED,
                hideDetailsWhenLocked = false,
                showPercentages = true,
                showClassDetails = false,
                showFacultyNames = true,
                showLastUpdated = false
            )
        )
        store.saveInstanceConfig(
            WidgetInstanceConfig(
                appWidgetId = 102,
                useCustomSettings = false,
                themeMode = WidgetThemeMode.LIGHT
            )
        )

        val eff101 = store.resolveEffectiveSettings(101)
        val eff102 = store.resolveEffectiveSettings(102)
        assertEquals(WidgetThemeMode.AMOLED, eff101.themeMode)
        assertFalse(eff101.hideDetailsWhenLocked)
        assertTrue(eff101.showFacultyNames)
        assertEquals(WidgetThemeMode.DARK, eff102.themeMode)
        assertTrue(eff102.hideDetailsWhenLocked)
        assertFalse(eff102.showFacultyNames)

        store.deleteInstanceConfig(101)
        assertEquals(WidgetThemeMode.DARK, store.resolveEffectiveSettings(101).themeMode)

        // Corrupt JSON gracefully falls back to safe defaults
        val parsed = WidgetPreferencesStore.parseGlobalSettings("{not valid json")
        assertTrue(parsed.hideDetailsWhenLocked)
        assertFalse(parsed.showFacultyNames)

        store.setSessionUnlocked(true)
        assertTrue(store.isSessionUnlocked())
        store.setSessionUnlocked(false)
        assertFalse(store.isSessionUnlocked())
    }

    // -----------------------------------------------------------------------
    // 9. Allowlisted deep links & sanitization
    // -----------------------------------------------------------------------

    @Test
    fun `deep links use explicit MainActivity, allowlist routes, and sanitize inputs`() {
        val intent = WidgetDeepLinks.buildIntent(
            context = context,
            route = WidgetDeepLinkRoute.MARK,
            periodId = "p1_math-2026",
            dateIso = "2026-12-21"
        )
        assertEquals("com.attendx.nova.MainActivity", intent.component?.className)
        val parsed = WidgetDeepLinks.parseIntent(intent)
        assertNotNull(parsed)
        assertEquals(WidgetDeepLinkRoute.MARK, parsed!!.route)
        assertEquals("p1_math-2026", parsed.periodId)
        assertEquals("2026-12-21", parsed.dateIso)

        WidgetDeepLinks.clearIntentExtras(intent)
        assertNull(WidgetDeepLinks.parseIntent(intent))

        // Invalid schemes, hosts, and routes must be rejected
        assertNull(WidgetDeepLinks.parseUriString("https://evil.example/mark"))
        assertNull(WidgetDeepLinks.parseUriString("attendx://other/mark"))
        assertNull(WidgetDeepLinks.parseUriString("attendx://widget/admin_reset"))
        assertNull(WidgetDeepLinks.parseIntent(Intent(Intent.ACTION_VIEW, Uri.parse("attendx://widget/unknown"))))

        // Injection strings are sanitized away
        assertEquals("", WidgetDeepLinks.sanitizePeriodId("../secret;drop"))
        assertEquals("", WidgetDeepLinks.sanitizeDateIso("not-a-date"))
        assertEquals("2026-12-21", WidgetDeepLinks.sanitizeDateIso(" 2026-12-21 "))
    }

    // -----------------------------------------------------------------------
    // 10. Chart & bitmap rendering across themes
    // -----------------------------------------------------------------------

    @Test
    fun `chart bitmaps render non-null bounded graphics across all themes`() {
        val snap = WidgetSnapshotBuilder.build(
            rosterCount = 10,
            periods = emptyList(),
            holidays = emptyList(),
            sessions = listOf(
                AttendanceSession(
                    dateIso = monday.toString(),
                    periodId = "daily",
                    entries = mapOf("1" to AttendanceStatus.PRESENT, "2" to AttendanceStatus.ABSENT)
                )
            ),
            preferences = AppPreferences(),
            isPinConfigured = false,
            isSessionUnlocked = true,
            date = monday,
            time = LocalTime.of(10, 0),
            zoneId = zoneId
        )

        listOf(ThemeMode.DARK, ThemeMode.LIGHT, ThemeMode.AMOLED).forEach { theme ->
            val palette = WidgetPalette.forTheme(theme)
            val ring = WidgetChartBitmaps.renderAttendanceRing(context, snap.livePercentage, 75, palette)
            val weekly = WidgetChartBitmaps.renderWeeklyBarChart(context, snap.weeklyDays, 75, palette)
            val monthly = WidgetChartBitmaps.renderMonthlyWeekChart(context, snap.monthlyWeeks, 75, palette)
            val progress = WidgetChartBitmaps.renderProgressBar(context, 0.65f, palette.accent.hashCode(), palette.cyan.hashCode(), palette.trackArgb)
            val ended = WidgetChartBitmaps.renderClassesEndedBadge(context, palette.green.hashCode())

            assertTrue(ring.width in 16..260 && ring.height in 16..260)
            assertTrue(weekly.width in 16..560 && weekly.height in 16..240)
            assertTrue(monthly.width in 16..560 && monthly.height in 16..220)
            assertTrue(progress.width in 16..560 && progress.height in 8..28)
            assertTrue(ended.width in 16..180 && ended.height in 16..180)
        }
    }
}
