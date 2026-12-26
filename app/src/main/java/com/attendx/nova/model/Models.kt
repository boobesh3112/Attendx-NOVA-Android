package com.attendx.nova.model

import androidx.compose.ui.graphics.Color
import com.attendx.nova.ui.theme.StatusAbsent
import com.attendx.nova.ui.theme.StatusLeave
import com.attendx.nova.ui.theme.StatusOnDuty
import com.attendx.nova.ui.theme.StatusOther
import com.attendx.nova.ui.theme.StatusPresent
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

enum class AttendanceStatus(
    val shortCode: String,
    val label: String,
    val color: Color,
    val countsAsPresent: Boolean
) {
    PRESENT("P", "Present", StatusPresent, true),
    ABSENT("A", "Absent", StatusAbsent, false),
    ON_DUTY("OD", "On Duty", StatusOnDuty, true),
    LEAVE("L", "Leave", StatusLeave, false),
    OTHER("O", "Other", StatusOther, false),
    UNMARKED("—", "Unmarked", Color(0xFF8B80A0), false);

    companion object {
        fun fromLegacy(raw: String?): AttendanceStatus {
            if (raw.isNullOrBlank()) return UNMARKED
            return when (raw.trim().lowercase()) {
                "present", "p" -> PRESENT
                "absent", "a" -> ABSENT
                "on duty", "on_duty", "od" -> ON_DUTY
                "leave", "l" -> LEAVE
                "other", "o" -> OTHER
                else -> entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OTHER
            }
        }
    }
}

data class Student(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val rollNumber: String,
    val registerNumber: String = "",
    val phone: String = "",
    val email: String = "",
    val gender: String = "Unspecified",
    val accommodation: String = "Day Scholar",
    val semester: String = "",
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

data class Faculty(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val title: String = "Assistant Professor",
    val department: String = "",
    val staffCode: String = "",
    val phone: String = "",
    val email: String = "",
    val subjects: List<String> = emptyList(),
    val isActive: Boolean = true,
    val isFavorite: Boolean = false
)

data class Period(
    val id: String = UUID.randomUUID().toString(),
    val dayOfWeek: Int = DayOfWeek.MONDAY.value, // 1 = Mon .. 7 = Sun
    val label: String,
    val subject: String,
    val code: String = "",
    val facultyName: String = "",
    val room: String = "",
    val startMinutes: Int, // minutes from midnight (e.g. 8:40 = 520)
    val endMinutes: Int,
    val isBreak: Boolean = false,
    val facultyId: String = "",
    val colorHex: String = ""
) {
    val startTimeFormatted: String get() = formatMinutes(startMinutes)
    val endTimeFormatted: String get() = formatMinutes(endMinutes)
    val durationMinutes: Int get() = (endMinutes - startMinutes).coerceAtLeast(0)

    fun isActiveNow(now: LocalTime): Boolean {
        val m = now.hour * 60 + now.minute
        return m in startMinutes until endMinutes
    }

    fun isCompleted(now: LocalTime): Boolean {
        val m = now.hour * 60 + now.minute
        return m >= endMinutes
    }

    fun progress(now: LocalTime): Float {
        if (endMinutes <= startMinutes) return 0f
        val m = now.hour * 60 + now.minute
        return ((m - startMinutes).toFloat() / (endMinutes - startMinutes).toFloat()).coerceIn(0f, 1f)
    }

    fun remainingMinutes(now: LocalTime): Int {
        val m = now.hour * 60 + now.minute
        return (endMinutes - m).coerceAtLeast(0)
    }

    companion object {
        fun formatMinutes(total: Int): String {
            val clamped = total.coerceIn(0, 23 * 60 + 59)
            val h = clamped / 60
            val m = clamped % 60
            return "%02d:%02d".format(h, m)
        }
    }
}

enum class HolidayType(val label: String) {
    NATIONAL("National"),
    FESTIVAL("Festival"),
    CAMPUS("Campus"),
    OBSERVANCE("Observance")
}

data class Holiday(
    val id: String = UUID.randomUUID().toString(),
    val dateIso: String, // YYYY-MM-DD
    val name: String,
    val type: HolidayType = HolidayType.CAMPUS,
    val description: String = "",
    val isCustom: Boolean = false
)

data class AttendanceSession(
    val dateIso: String,
    val periodId: String = "daily",
    val entries: Map<String, AttendanceStatus> = emptyMap(),
    val isLocked: Boolean = false,
    val savedAt: Long = 0L
) {
    val sessionKey: String get() = "$dateIso|$periodId"
    val presentCount: Int get() = entries.values.count { it == AttendanceStatus.PRESENT }
    val absentCount: Int get() = entries.values.count { it == AttendanceStatus.ABSENT }
    val onDutyCount: Int get() = entries.values.count { it == AttendanceStatus.ON_DUTY }
    val leaveCount: Int get() = entries.values.count { it == AttendanceStatus.LEAVE }
    val otherCount: Int get() = entries.values.count { it == AttendanceStatus.OTHER }
    val markedCount: Int get() = entries.values.count { it != AttendanceStatus.UNMARKED }
    val attendedCount: Int get() = presentCount + onDutyCount
}

data class ClassProfile(
    val repName: String = "Class Representative",
    val repEmail: String = "",
    val repRoll: String = "",
    val institution: String = "",
    val department: String = "",
    val branch: String = "",
    val semester: String = "Semester 1",
    val year: String = "1st Year",
    val section: String = "Section A",
    val tutorName: String = "",
    val phone: String = "",
    val photoPath: String = "",
    val className: String = "",
    val academicYearStart: Int = 0,
    val academicYearEnd: Int = 0,
    val tutorPhone: String = "",
    val tutorEmail: String = ""
) {
    val academicYearLabel: String
        get() = if (academicYearStart > 0 && academicYearEnd > academicYearStart) {
            "$academicYearStart–$academicYearEnd"
        } else ""

    val initials: String
        get() = repName
            .trim()
            .split(Regex("\\s+"))
            .mapNotNull { it.firstOrNull()?.uppercase() }
            .take(2)
            .joinToString("")
            .ifBlank { "CR" }

    val classLabel: String
        get() = listOf(className.ifBlank { department }, section)
            .filter { it.isNotBlank() }
            .joinToString(" • ")
            .ifBlank { "Set up your class" }
}

data class AppPreferences(
    val themeModeName: String = "DARK",
    val accentName: String = "PURPLE",
    val animationModeName: String = "BALANCED",
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val voiceAlertsEnabled: Boolean = false,
    val lowAttendanceThreshold: Int = 75,
    val onboardingCompleted: Boolean = false,
    val postSetupIntroPending: Boolean = false,
    val postSetupIntroCompleted: Boolean = false,
    val termsAccepted: Boolean = false,
    val privacyAccepted: Boolean = false,
    val onboardingStepIndex: Int = 0,
    val lastBackupAtMs: Long = 0L,
    val dynamicThemeEnabled: Boolean = false,
    val animatedIconsEnabled: Boolean = true,
    val soundVolume: Float = 0.8f,
    val hapticIntensity: Float = 0.7f,
    val hapticPattern: String = "SINGLE",
    val ttsSpeed: Float = 1.0f,
    val ttsVolume: Float = 0.8f,
    val ttsGreetingEnabled: Boolean = false,
    val pushNotificationsEnabled: Boolean = false,
    val lowAttendanceAlertEnabled: Boolean = true,
    val periodReminderEnabled: Boolean = false,
    val shakeGestureEnabled: Boolean = false,
    val shakeSensitivity: Float = 0.65f,
    val shakeAction: String = "OPEN_MARK",
    val shakeBaselineOffset: Float = 0f,
    val aiCompanionId: String = "ALEX",
    val backupReminderFrequency: String = "NEVER",
    val autoLogoutTimeout: String = "NEVER"
)

data class BackupHistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val action: String, // "BACKUP" or "RESTORE"
    val format: String = "JSON",
    val studentsCount: Int = 0,
    val sessionsCount: Int = 0,
    val sizeBytes: Long = 0L,
    val timestampMs: Long = System.currentTimeMillis()
)

data class LoginHistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val method: String,
    val status: String,
    val detail: String = "",
    val timestampMs: Long = System.currentTimeMillis()
)

data class ActivityEntry(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val subtitle: String,
    val timestampMs: Long = System.currentTimeMillis()
)

data class StudentAttendanceStat(
    val student: Student,
    val presentSessions: Int,
    val onDutySessions: Int,
    val absentSessions: Int,
    val leaveSessions: Int,
    val otherSessions: Int,
    val totalMarked: Int
) {
    val attended: Int get() = presentSessions + onDutySessions
    val percentage: Float?
        get() = if (totalMarked == 0) null else (attended.toFloat() / totalMarked.toFloat()) * 100f

    fun classesNeededFor(targetPercent: Int): Int {
        if (totalMarked == 0) return 0
        val t = targetPercent / 100.0
        if (t >= 1.0) return 0
        val current = attended.toDouble() / totalMarked.toDouble()
        if (current >= t) return 0
        val needed = kotlin.math.ceil((t * totalMarked - attended) / (1.0 - t)).toInt()
        return needed.coerceAtLeast(1)
    }
}

data class DayAttendancePoint(
    val date: LocalDate,
    val present: Int,
    val onDuty: Int,
    val absent: Int,
    val leave: Int,
    val other: Int,
    val totalMarked: Int
) {
    val attended: Int get() = present + onDuty
    val percentage: Float?
        get() = if (totalMarked == 0) null else (attended.toFloat() / totalMarked.toFloat()) * 100f
}

enum class ExportFormat(val label: String, val ext: String, val mimeType: String) {
    PDF("PDF", "pdf", "application/pdf"),
    CSV("CSV", "csv", "text/csv"),
    MARKDOWN("Markdown", "md", "text/markdown"),
    JSON("JSON", "json", "application/json"),
    TXT("TXT", "txt", "text/plain")
}

enum class ExportScope(val label: String) {
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    THIS_WEEK("This Week"),
    LAST_7_DAYS("Last 7 Days"),
    THIS_MONTH("This Month"),
    LAST_30_DAYS("Last 30 Days"),
    ALL_TIME("All Time")
}

enum class AppDestination(val label: String) {
    HOME("Home"),
    MARK("Mark"),
    SCHEDULE("Schedule"),
    MORE("More"),
    SETTINGS("Settings")
}

enum class SecondaryRoute {
    NONE,
    STUDENTS,
    FACULTY,
    REPORTS,
    CALENDAR,
    HOLIDAYS,
    EXPORT,
    PRIVACY_POLICY,
    TERMS_CONDITIONS,
    SETTINGS_ACCOUNT,
    SETTINGS_SECURITY,
    SETTINGS_APPEARANCE,
    SETTINGS_NOTIFICATIONS,
    SETTINGS_AI_COMPANION,
    SETTINGS_DATA_BACKUP,
    SETTINGS_STORAGE,
    SETTINGS_WIDGETS,
    SETTINGS_ABOUT
}
