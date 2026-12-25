package com.attendx.nova.data

import com.attendx.nova.model.AttendanceStatus
import com.attendx.nova.model.Student
import com.attendx.nova.model.StudentAttendanceStat
import java.net.URLEncoder
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

enum class RosterFilter(val label: String) {
    ALL("All"),
    PRESENT("Present"),
    ABSENT("Absent"),
    ON_DUTY("On Duty"),
    LEAVE("Leave"),
    OTHER("Other"),
    UNMARKED("Unmarked");

    fun matches(status: AttendanceStatus): Boolean = when (this) {
        ALL -> true
        PRESENT -> status == AttendanceStatus.PRESENT
        ABSENT -> status == AttendanceStatus.ABSENT
        ON_DUTY -> status == AttendanceStatus.ON_DUTY
        LEAVE -> status == AttendanceStatus.LEAVE
        OTHER -> status == AttendanceStatus.OTHER
        UNMARKED -> status == AttendanceStatus.UNMARKED
    }
}

enum class RosterSortMode(val label: String) {
    ROLL_ASC("Roll ↑"),
    ROLL_DESC("Roll ↓"),
    NAME_ASC("Name ↑"),
    NAME_DESC("Name ↓"),
    RATE_DESC("Rate ↓")
}

data class RosterQueryResult(
    val students: List<Student>,
    val counts: Map<RosterFilter, Int>,
    val totalCount: Int
)

enum class SwipeStage {
    NONE,
    PREVIEW,
    COMMIT
}

data class SwipeEvaluation(
    val clampedDp: Float,
    val targetStatus: AttendanceStatus?,
    val stage: SwipeStage,
    val progress: Float
)

/**
 * Pure-JVM swipe policy derived from Stitch Designs/mark_attendance/code.html:
 * - Drag right -> Present (P)
 * - Drag left  -> Absent (A)
 * - Disabled when session is locked or loading
 * - Vertical-scroll cancellation prevents accidental marking while scrolling the roster
 */
object SwipeGesturePolicy {
    const val PREVIEW_THRESHOLD_DP = 24f
    const val COMMIT_THRESHOLD_DP = 56f
    const val MAX_DRAG_DP = 84f
    const val VERTICAL_CANCEL_DX_DP = 10f

    fun evaluate(deltaDp: Float, isLocked: Boolean): SwipeEvaluation {
        if (isLocked || deltaDp == 0f) {
            return SwipeEvaluation(0f, null, SwipeStage.NONE, 0f)
        }
        val clamped = deltaDp.coerceIn(-MAX_DRAG_DP, MAX_DRAG_DP)
        val absDx = abs(clamped)
        val target = when {
            clamped > 0f -> AttendanceStatus.PRESENT
            clamped < 0f -> AttendanceStatus.ABSENT
            else -> null
        }
        val stage = when {
            absDx >= COMMIT_THRESHOLD_DP -> SwipeStage.COMMIT
            absDx >= PREVIEW_THRESHOLD_DP -> SwipeStage.PREVIEW
            else -> SwipeStage.NONE
        }
        val progress = (absDx / COMMIT_THRESHOLD_DP).coerceIn(0f, 1f)
        return SwipeEvaluation(clamped, if (stage == SwipeStage.NONE) null else target, stage, progress)
    }

    fun resolveCommit(deltaDp: Float, isLocked: Boolean): AttendanceStatus? {
        if (isLocked) return null
        return when {
            deltaDp >= COMMIT_THRESHOLD_DP -> AttendanceStatus.PRESENT
            deltaDp <= -COMMIT_THRESHOLD_DP -> AttendanceStatus.ABSENT
            else -> null
        }
    }

    fun shouldCancelForVerticalScroll(
        totalDxDp: Float,
        totalDyDp: Float,
        alreadyLockedHorizontal: Boolean
    ): Boolean {
        if (alreadyLockedHorizontal) return false
        return abs(totalDyDp) > abs(totalDxDp) && abs(totalDxDp) < VERTICAL_CANCEL_DX_DP
    }
}

data class AttendanceReportPayload(
    val message: String,
    val emailSubject: String,
    val selectedDate: LocalDate,
    val dateLabel: String,
    val periodLabel: String,
    val isToday: Boolean,
    val hasUnsavedDraft: Boolean,
    val isLocked: Boolean,
    val absentCount: Int,
    val onDutyCount: Int,
    val unmarkedCount: Int,
    val markedCount: Int,
    val totalStudents: Int
)

data class WhatsAppTargetResult(
    val normalizedDigits: String?,
    val uriString: String?,
    val error: String?,
    val warning: String?
)

data class MailtoTargetResult(
    val uriString: String?,
    val error: String?
)

/**
 * Pure-JVM helpers for Mark Attendance search/filter/sort, live report formatting,
 * and safe external WhatsApp / Email intent payload construction.
 */
object AttendanceReportBuilder {

    private val REPORT_DATE_FORMAT = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.ENGLISH)

    fun naturalRollComparator(): Comparator<String> = Comparator { a, b ->
        compareNatural(a.trim().lowercase(Locale.ROOT), b.trim().lowercase(Locale.ROOT))
    }

    private fun compareNatural(a: String, b: String): Int {
        var ia = 0
        var ib = 0
        while (ia < a.length && ib < b.length) {
            val ca = a[ia]
            val cb = b[ib]
            if (ca.isDigit() && cb.isDigit()) {
                var ea = ia
                while (ea < a.length && a[ea].isDigit()) ea++
                var eb = ib
                while (eb < b.length && b[eb].isDigit()) eb++
                val numA = a.substring(ia, ea).trimStart('0').ifEmpty { "0" }
                val numB = b.substring(ib, eb).trimStart('0').ifEmpty { "0" }
                if (numA.length != numB.length) return numA.length - numB.length
                val cmp = numA.compareTo(numB)
                if (cmp != 0) return cmp
                // Tie-break equal numeric value by raw segment length so "01" vs "1" stays deterministic
                if ((ea - ia) != (eb - ib)) return (ea - ia) - (eb - ib)
                ia = ea
                ib = eb
            } else {
                if (ca != cb) return ca - cb
                ia++
                ib++
            }
        }
        return (a.length - ia) - (b.length - ib)
    }

    fun computeFilterCounts(
        students: List<Student>,
        entries: Map<String, AttendanceStatus>
    ): Map<RosterFilter, Int> {
        val counts = mutableMapOf<RosterFilter, Int>()
        counts[RosterFilter.ALL] = students.size
        counts[RosterFilter.PRESENT] = 0
        counts[RosterFilter.ABSENT] = 0
        counts[RosterFilter.ON_DUTY] = 0
        counts[RosterFilter.LEAVE] = 0
        counts[RosterFilter.OTHER] = 0
        counts[RosterFilter.UNMARKED] = 0
        for (student in students) {
            val status = entries[student.id] ?: AttendanceStatus.UNMARKED
            val key = when (status) {
                AttendanceStatus.PRESENT -> RosterFilter.PRESENT
                AttendanceStatus.ABSENT -> RosterFilter.ABSENT
                AttendanceStatus.ON_DUTY -> RosterFilter.ON_DUTY
                AttendanceStatus.LEAVE -> RosterFilter.LEAVE
                AttendanceStatus.OTHER -> RosterFilter.OTHER
                AttendanceStatus.UNMARKED -> RosterFilter.UNMARKED
            }
            counts[key] = (counts[key] ?: 0) + 1
        }
        return counts
    }

    fun filterAndSortRoster(
        students: List<Student>,
        entries: Map<String, AttendanceStatus>,
        statsMap: Map<String, StudentAttendanceStat>,
        query: String,
        filter: RosterFilter,
        sortMode: RosterSortMode
    ): RosterQueryResult {
        val counts = computeFilterCounts(students, entries)
        val trimmedQuery = query.trim()

        val filtered = students.filter { student ->
            val matchesQuery = trimmedQuery.isEmpty() ||
                student.name.contains(trimmedQuery, ignoreCase = true) ||
                student.rollNumber.contains(trimmedQuery, ignoreCase = true) ||
                student.registerNumber.contains(trimmedQuery, ignoreCase = true)
            val status = entries[student.id] ?: AttendanceStatus.UNMARKED
            matchesQuery && filter.matches(status)
        }

        val rollCmp = naturalRollComparator()
        val comparator: Comparator<Student> = when (sortMode) {
            RosterSortMode.ROLL_ASC -> Comparator<Student> { a, b -> rollCmp.compare(a.rollNumber, b.rollNumber) }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
                .thenBy { it.id }

            RosterSortMode.ROLL_DESC -> Comparator<Student> { a, b -> rollCmp.compare(b.rollNumber, a.rollNumber) }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
                .thenBy { it.id }

            RosterSortMode.NAME_ASC -> compareBy<Student, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
                .thenComparator { a, b -> rollCmp.compare(a.rollNumber, b.rollNumber) }
                .thenBy { it.id }

            RosterSortMode.NAME_DESC -> compareByDescending<Student, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
                .thenComparator { a, b -> rollCmp.compare(a.rollNumber, b.rollNumber) }
                .thenBy { it.id }

            RosterSortMode.RATE_DESC -> compareByDescending<Student> { statsMap[it.id]?.percentage ?: -1f }
                .thenComparator { a, b -> rollCmp.compare(a.rollNumber, b.rollNumber) }
                .thenBy { it.id }
        }

        return RosterQueryResult(
            students = filtered.sortedWith(comparator),
            counts = counts,
            totalCount = students.size
        )
    }

    fun greetingForTime(time: LocalTime): String = when {
        time.hour < 12 -> "Good Morning"
        time.hour < 17 -> "Good Afternoon"
        else -> "Good Evening"
    }

    /**
     * Uses the tutor's explicit title only when unambiguously present in tutorName.
     * Otherwise defaults to "Sir/Ma'am".
     */
    fun tutorSalutation(tutorName: String): String {
        val cleaned = tutorName.trim()
        if (cleaned.isEmpty()) return "Sir/Ma'am"
        val lower = cleaned.lowercase(Locale.ROOT)
        return when {
            lower.contains("ma'am") || lower.contains("madam") -> "Ma'am"
            Regex("\\bsir\\b").containsMatchIn(lower) -> "Sir"
            lower.startsWith("dr.") || lower.startsWith("dr ") ||
                lower.startsWith("prof.") || lower.startsWith("prof ") -> cleaned
            else -> "Sir/Ma'am"
        }
    }

    fun formatReportDate(date: LocalDate): String = date.format(REPORT_DATE_FORMAT)

    fun buildEmailSubject(selectedDate: LocalDate, periodLabel: String): String {
        val dateText = formatReportDate(selectedDate)
        val cleanPeriod = periodLabel.trim().ifBlank { "Daily Roll Call" }
        return "Attendance Report — $dateText • $cleanPeriod"
    }

    /**
     * Generates the attendance message preview using the exact required structure.
     * UNMARKED students are NEVER counted as absent.
     * Past or future dates avoid "Today's absentees" and explicitly include the selected date.
     */
    fun buildAttendanceReportPayload(
        selectedDate: LocalDate,
        today: LocalDate,
        nowTime: LocalTime,
        periodLabel: String,
        students: List<Student>,
        entries: Map<String, AttendanceStatus>,
        tutorName: String,
        hasUnsavedDraft: Boolean,
        isLocked: Boolean
    ): AttendanceReportPayload {
        val rollCmp = naturalRollComparator()
        val stableOrder = Comparator<Student> { a, b -> rollCmp.compare(a.rollNumber, b.rollNumber) }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            .thenBy { it.id }

        val absentees = students
            .filter { entries[it.id] == AttendanceStatus.ABSENT }
            .sortedWith(stableOrder)
        val onDuty = students
            .filter { entries[it.id] == AttendanceStatus.ON_DUTY }
            .sortedWith(stableOrder)
        val markedCount = students.count {
            (entries[it.id] ?: AttendanceStatus.UNMARKED) != AttendanceStatus.UNMARKED
        }
        val unmarkedCount = (students.size - markedCount).coerceAtLeast(0)

        val isToday = selectedDate == today
        val dateLabel = formatReportDate(selectedDate)
        val greeting = greetingForTime(nowTime)
        val salutation = tutorSalutation(tutorName)
        val absentHeading = if (isToday) "Today's absentees:" else "Absentees on $dateLabel:"

        val sb = StringBuilder()
        sb.append("$greeting $salutation,\n\n")
        sb.append("$absentHeading\n\n")
        if (absentees.isEmpty()) {
            sb.append("None\n")
        } else {
            absentees.forEachIndexed { idx, s ->
                sb.append("${idx + 1}. ${formatStudentLine(s)}\n")
            }
        }
        sb.append("\nOn Duty:\n\n")
        if (onDuty.isEmpty()) {
            sb.append("None\n")
        } else {
            onDuty.forEachIndexed { idx, s ->
                sb.append("${idx + 1}. ${formatStudentLine(s)}\n")
            }
        }
        sb.append("\nThank You")

        val cleanPeriod = periodLabel.trim().ifBlank { "Daily Roll Call" }
        return AttendanceReportPayload(
            message = sb.toString(),
            emailSubject = buildEmailSubject(selectedDate, cleanPeriod),
            selectedDate = selectedDate,
            dateLabel = dateLabel,
            periodLabel = cleanPeriod,
            isToday = isToday,
            hasUnsavedDraft = hasUnsavedDraft,
            isLocked = isLocked,
            absentCount = absentees.size,
            onDutyCount = onDuty.size,
            unmarkedCount = unmarkedCount,
            markedCount = markedCount,
            totalStudents = students.size
        )
    }

    private fun formatStudentLine(student: Student): String {
        val name = student.name.trim().ifBlank { "Unnamed Student" }
        val roll = student.rollNumber.trim()
        return if (roll.isBlank()) name else "$name ($roll)"
    }

    fun encodeQueryComponent(value: String): String {
        return URLEncoder.encode(value, Charsets.UTF_8.name())
            .replace("+", "%20")
    }

    /**
     * Normalizes a saved tutor phone number for WhatsApp's `wa.me` deep link.
     * Preserves validation via ProfileValidation and flags numbers missing an explicit country code.
     */
    fun buildWhatsAppTarget(rawPhone: String, message: String): WhatsAppTargetResult {
        val trimmed = rawPhone.trim()
        if (trimmed.isEmpty()) {
            return WhatsAppTargetResult(
                normalizedDigits = null,
                uriString = null,
                error = "No tutor phone number saved in Profile.",
                warning = null
            )
        }
        val validationError = ProfileValidation.validatePhone(trimmed, "Tutor phone")
        if (validationError != null) {
            return WhatsAppTargetResult(
                normalizedDigits = null,
                uriString = null,
                error = validationError,
                warning = null
            )
        }
        val hasInternationalPrefix = trimmed.startsWith("+") || trimmed.startsWith("00")
        var digits = trimmed.filter { it.isDigit() }
        if (trimmed.startsWith("00") && digits.length > 2) {
            digits = digits.drop(2)
        }
        if (digits.length !in 7..15) {
            return WhatsAppTargetResult(
                normalizedDigits = null,
                uriString = null,
                error = "Tutor phone must contain 7 to 15 digits including country code.",
                warning = null
            )
        }
        val warning = if (!hasInternationalPrefix && digits.length <= 10) {
            "Add a country code (for example +91...) in Edit Profile if WhatsApp cannot find this number."
        } else null
        val uri = "https://wa.me/$digits?text=${encodeQueryComponent(message)}"
        return WhatsAppTargetResult(
            normalizedDigits = digits,
            uriString = uri,
            error = null,
            warning = warning
        )
    }

    fun buildMailtoTarget(rawEmail: String, subject: String, body: String): MailtoTargetResult {
        val trimmed = rawEmail.trim()
        val emailError = ProfileValidation.validateEmail(trimmed, required = true)
        if (emailError != null) {
            val friendly = if (trimmed.isEmpty()) "No tutor email saved in Profile." else emailError
            return MailtoTargetResult(uriString = null, error = friendly)
        }
        val encodedEmail = encodeQueryComponent(trimmed).replace("%40", "@")
        val uri = "mailto:$encodedEmail?subject=${encodeQueryComponent(subject)}&body=${encodeQueryComponent(body)}"
        return MailtoTargetResult(uriString = uri, error = null)
    }
}
