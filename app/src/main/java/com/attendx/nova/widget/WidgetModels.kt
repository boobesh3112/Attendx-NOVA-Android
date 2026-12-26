package com.attendx.nova.widget

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.attendx.nova.data.ScheduleDayStatus
import com.attendx.nova.ui.theme.ThemeMode

/**
 * All 8 native Jetpack Glance home-screen widgets exposed in the Android widget picker.
 */
enum class WidgetKind(
    val id: String,
    val title: String,
    val subtitle: String,
    val pickerDescription: String,
    val defaultSizeLabel: String,
    val supportedSizesLabel: String,
    val defaultRoute: WidgetDeepLinkRoute
) {
    LIVE_ATTENDANCE(
        id = "live_attendance",
        title = "Live Attendance",
        subtitle = "Today's ring, counts & status",
        pickerDescription = "Live attendance percentage, circular progress ring, Present/Absent/OD counts and last updated time.",
        defaultSizeLabel = "2×2",
        supportedSizesLabel = "1×1 • 2×2 • 4×1 • 4×2 • 4×4",
        defaultRoute = WidgetDeepLinkRoute.HOME
    ),
    TODAY_SCHEDULE(
        id = "today_schedule",
        title = "Today's Schedule",
        subtitle = "Current, next & Classes Ended",
        pickerDescription = "Current and next period with times, progress, breaks, holidays and the Classes Ended state.",
        defaultSizeLabel = "4×2",
        supportedSizesLabel = "1×1 • 2×2 • 4×1 • 4×2 • 4×4",
        defaultRoute = WidgetDeepLinkRoute.SCHEDULE
    ),
    QUICK_MARK(
        id = "quick_mark",
        title = "Quick Mark Attendance",
        subtitle = "Status & one-tap open",
        pickerDescription = "Shows whether today's roll call is saved, locked or pending, and opens Mark Attendance directly.",
        defaultSizeLabel = "2×2",
        supportedSizesLabel = "1×1 • 2×2 • 4×1 • 4×2 • 4×4",
        defaultRoute = WidgetDeepLinkRoute.MARK
    ),
    WEEKLY_ATTENDANCE(
        id = "weekly_attendance",
        title = "Weekly Attendance",
        subtitle = "7-day chart & daily summaries",
        pickerDescription = "Weekly average percentage with a crisp 7-day bar chart and daily attendance breakdown.",
        defaultSizeLabel = "4×2",
        supportedSizesLabel = "1×1 • 2×2 • 4×1 • 4×2 • 4×4",
        defaultRoute = WidgetDeepLinkRoute.REPORTS_WEEKLY
    ),
    MONTHLY_ATTENDANCE(
        id = "monthly_attendance",
        title = "Monthly Attendance",
        subtitle = "Trend, goal & monthly totals",
        pickerDescription = "Monthly attendance percentage, trend vs previous month, goal progress and weekly breakdown.",
        defaultSizeLabel = "4×2",
        supportedSizesLabel = "1×1 • 2×2 • 4×1 • 4×2 • 4×4",
        defaultRoute = WidgetDeepLinkRoute.REPORTS_MONTHLY
    ),
    STREAK(
        id = "streak",
        title = "Attendance Streak",
        subtitle = "Current, best & 7-day dots",
        pickerDescription = "Your Class Logging Streak, best record, recent 7-day indicators and motivational progress.",
        defaultSizeLabel = "2×2",
        supportedSizesLabel = "1×1 • 2×2 • 4×1 • 4×2 • 4×4",
        defaultRoute = WidgetDeepLinkRoute.HOME
    ),
    NEXT_CLASS(
        id = "next_class",
        title = "Next Class Countdown",
        subtitle = "Time remaining or start time",
        pickerDescription = "Countdown to your next class with subject, start time, break, holiday and no-class states.",
        defaultSizeLabel = "4×1",
        supportedSizesLabel = "1×1 • 2×2 • 4×1 • 4×2 • 4×4",
        defaultRoute = WidgetDeepLinkRoute.SCHEDULE
    ),
    DASHBOARD(
        id = "dashboard",
        title = "AttendX Dashboard",
        subtitle = "Attendance, schedule & actions",
        pickerDescription = "Combined attendance ring, live class status, quick navigation actions and weekly chart.",
        defaultSizeLabel = "4×4",
        supportedSizesLabel = "1×1 • 2×2 • 4×1 • 4×2 • 4×4",
        defaultRoute = WidgetDeepLinkRoute.HOME
    );

    companion object {
        fun fromId(id: String?): WidgetKind? = entries.firstOrNull { it.id == id }
    }
}

enum class WidgetThemeMode(val label: String) {
    FOLLOW_APP("Follow App"),
    DARK("Dark Violet"),
    LIGHT("Light Lavender"),
    AMOLED("AMOLED Black");

    fun resolve(appTheme: ThemeMode): ThemeMode = when (this) {
        FOLLOW_APP -> appTheme
        DARK -> ThemeMode.DARK
        LIGHT -> ThemeMode.LIGHT
        AMOLED -> ThemeMode.AMOLED
    }

    companion object {
        fun fromName(name: String?): WidgetThemeMode =
            entries.firstOrNull { it.name == name } ?: FOLLOW_APP
    }
}

/**
 * Five responsive layout tiers matching Android launcher resize bounds.
 */
enum class WidgetSizeTier(val label: String, val previewDp: DpSize) {
    SMALL_1X1("1×1", DpSize(56.dp, 56.dp)),
    WIDE_4X1("4×1", DpSize(250.dp, 64.dp)),
    MEDIUM_2X2("2×2", DpSize(130.dp, 130.dp)),
    LARGE_4X2("4×2", DpSize(250.dp, 136.dp)),
    XLARGE_4X4("4×4", DpSize(250.dp, 260.dp));

    companion object {
        val RESPONSIVE_BUCKETS: Set<DpSize> = entries.map { it.previewDp }.toSet()

        fun classify(widthDp: Float, heightDp: Float): WidgetSizeTier = when {
            widthDp < 110f && heightDp < 110f -> SMALL_1X1
            widthDp >= 210f && heightDp < 108f -> WIDE_4X1
            widthDp >= 210f && heightDp >= 215f -> XLARGE_4X4
            widthDp >= 200f && heightDp >= 108f -> LARGE_4X2
            widthDp >= 110f && heightDp < 96f -> WIDE_4X1
            else -> MEDIUM_2X2
        }
    }
}

/**
 * Global widget settings defaulting to privacy-friendly values:
 * - Faculty names hidden by default
 * - Sensitive details masked when the app PIN lock is engaged
 * - Student names, phone numbers, emails and credentials are NEVER displayed on widgets
 */
data class WidgetGlobalSettings(
    val themeMode: WidgetThemeMode = WidgetThemeMode.FOLLOW_APP,
    val hideDetailsWhenLocked: Boolean = true,
    val showPercentages: Boolean = true,
    val showClassDetails: Boolean = true,
    val showFacultyNames: Boolean = false,
    val showLastUpdated: Boolean = true
)

/**
 * Independent configuration override stored per placed `appWidgetId`.
 */
data class WidgetInstanceConfig(
    val appWidgetId: Int,
    val useCustomSettings: Boolean = false,
    val themeMode: WidgetThemeMode = WidgetThemeMode.FOLLOW_APP,
    val hideDetailsWhenLocked: Boolean = true,
    val showPercentages: Boolean = true,
    val showClassDetails: Boolean = true,
    val showFacultyNames: Boolean = false,
    val showLastUpdated: Boolean = true
) {
    fun resolveEffective(global: WidgetGlobalSettings): WidgetGlobalSettings =
        if (!useCustomSettings) global
        else WidgetGlobalSettings(
            themeMode = themeMode,
            hideDetailsWhenLocked = hideDetailsWhenLocked,
            showPercentages = showPercentages,
            showClassDetails = showClassDetails,
            showFacultyNames = showFacultyNames,
            showLastUpdated = showLastUpdated
        )
}

enum class QuickMarkStatus(val label: String) {
    LOCKED("Locked"),
    SAVED("Saved"),
    PENDING("Pending"),
    HOLIDAY("Holiday"),
    NO_ROSTER("No Roster")
}

data class WidgetPeriodSummary(
    val id: String,
    val label: String,
    val subject: String,
    val facultyName: String,
    val room: String,
    val startTimeFormatted: String,
    val endTimeFormatted: String,
    val startMinutes: Int,
    val endMinutes: Int,
    val isBreak: Boolean,
    val isActive: Boolean,
    val isCompleted: Boolean,
    val remainingMinutes: Int,
    val progress: Float
)

data class WidgetDayBar(
    val label: String,
    val dateIso: String,
    val percentage: Float?, // null = no data (distinct from 0f!)
    val attended: Int,
    val totalMarked: Int,
    val isToday: Boolean
)

data class WidgetWeekBar(
    val label: String,
    val percentage: Float?,
    val attended: Int,
    val totalMarked: Int
)

data class WidgetStreakDot(
    val label: String,
    val isLogged: Boolean,
    val isHoliday: Boolean,
    val isSunday: Boolean,
    val isToday: Boolean
)

/**
 * Lightweight, privacy-safe snapshot consumed by all 8 Glance widgets and Settings previews.
 * Contains ZERO student names, roll numbers, phone numbers, emails, passwords, or PINs.
 */
data class WidgetDataSnapshot(
    val dateIso: String,
    val dateLabel: String,
    val updatedAtLabel: String,
    val updatedAtEpochMs: Long,
    val appThemeMode: ThemeMode,
    val accentName: String,
    val lowAttendanceThreshold: Int,
    val isPinConfigured: Boolean,
    val isSessionUnlocked: Boolean,
    val rosterSize: Int,
    // Live attendance (today)
    val livePercentage: Float?,
    val livePresent: Int,
    val liveAbsent: Int,
    val liveOnDuty: Int,
    val liveLeave: Int,
    val liveTotalMarked: Int,
    val liveSessionCount: Int,
    val liveSourceLabel: String,
    // Schedule & countdown
    val scheduleStatus: ScheduleDayStatus,
    val holidayName: String,
    val currentPeriod: WidgetPeriodSummary?,
    val nextClass: WidgetPeriodSummary?,
    val todayPeriods: List<WidgetPeriodSummary>,
    val completedClassCount: Int,
    val totalClassCount: Int,
    val minutesUntilNextClass: Int?,
    val nextTransitionEpochMs: Long?,
    // Quick mark status (does NOT modify records)
    val quickMarkStatus: QuickMarkStatus,
    val quickMarkTargetPeriodId: String,
    val quickMarkPeriodLabel: String,
    val quickMarkSavedCount: Int,
    // Weekly summary
    val weeklyPercentage: Float?,
    val weeklyAttended: Int,
    val weeklyTotalMarked: Int,
    val weeklyLoggedDays: Int,
    val weeklyDays: List<WidgetDayBar>,
    // Monthly summary
    val monthLabel: String,
    val monthlyPercentage: Float?,
    val previousMonthPercentage: Float?,
    val monthlyTrendDelta: Float?, // null if either month lacks data
    val monthlyAttended: Int,
    val monthlyTotalMarked: Int,
    val monthlyLoggedDays: Int,
    val monthlyWeeks: List<WidgetWeekBar>,
    // Class Logging Streak
    val currentStreak: Int,
    val bestStreak: Int,
    val totalLoggedDays: Int,
    val nextMilestone: Int,
    val milestoneProgress: Float,
    val streakDots: List<WidgetStreakDot>,
    val motivationalMessage: String
) {
    /** True when the app is PIN-protected, locked, and the widget privacy setting masks data. */
    fun shouldMaskForLock(settings: WidgetGlobalSettings): Boolean =
        isPinConfigured && !isSessionUnlocked && settings.hideDetailsWhenLocked

    val remainingClassCount: Int get() = (totalClassCount - completedClassCount).coerceAtLeast(0)

    val classStatusShortLabel: String
        get() = when (scheduleStatus) {
            ScheduleDayStatus.HOLIDAY -> "Holiday"
            ScheduleDayStatus.NO_TIMETABLE -> "No Classes"
            ScheduleDayStatus.BEFORE_CLASS -> "Before Class"
            ScheduleDayStatus.IN_CLASS -> "In Class"
            ScheduleDayStatus.BREAK -> "Break"
            ScheduleDayStatus.BETWEEN_CLASSES -> "Between"
            ScheduleDayStatus.AFTER_CLASS -> "Classes Ended"
        }
}

/**
 * Validated, allowlisted deep-link destinations opened from widget taps.
 */
enum class WidgetDeepLinkRoute(val path: String) {
    HOME("home"),
    MARK("mark"),
    SCHEDULE("schedule"),
    REPORTS_WEEKLY("reports_weekly"),
    REPORTS_MONTHLY("reports_monthly"),
    WIDGET_SETTINGS("widget_settings");

    companion object {
        fun fromPath(path: String?): WidgetDeepLinkRoute? =
            entries.firstOrNull { it.path == path }
    }
}

data class WidgetDeepLink(
    val route: WidgetDeepLinkRoute,
    val periodId: String = "",
    val dateIso: String = ""
)
