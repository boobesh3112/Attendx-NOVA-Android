package com.attendx.nova.data

import java.io.File
import kotlin.math.abs
import kotlin.math.sqrt

/** Confirmed project metadata constants (version read dynamically from PackageManager). */
object AttendXMetadata {
    const val OFFICIAL_CREATOR = "boobesh3112"
    const val OFFICIAL_REPO_NAME = "Attendx-NOVA-Android"
    const val OFFICIAL_REPO_URL = "https://github.com/boobesh3112/Attendx-NOVA-Android"
    const val OFFICIAL_PROFILE_URL = "https://github.com/boobesh3112"
    const val SHARE_TEXT = "AttendX Nova — Offline-first attendance, timetable & analytics manager for college class representatives."
}

/** Selectable AI Companion presentation styles linked to the Nova chatbot sheet. */
enum class CompanionStyle(
    val id: String,
    val displayName: String,
    val roleLabel: String,
    val tagline: String,
    val accentHex: Long,
    val secondaryHex: Long,
    val emoji: String,
    val isEnabled: Boolean = true
) {
    ALEX(
        id = "ALEX",
        displayName = "Alex",
        roleLabel = "Balanced Copilot",
        tagline = "Calm, crisp attendance & timetable helper",
        accentHex = 0xFF8B5CF6,
        secondaryHex = 0xFFEC4899,
        emoji = "🤖"
    ),
    ARIA(
        id = "ARIA",
        displayName = "Aria",
        roleLabel = "Warm Mentor",
        tagline = "Friendly academic reminders & summaries",
        accentHex = 0xFFEC4899,
        secondaryHex = 0xFFA78BFA,
        emoji = "✨"
    ),
    CYPHER(
        id = "CYPHER",
        displayName = "Cypher",
        roleLabel = "Data Analyst",
        tagline = "Direct metrics, thresholds & trends focus",
        accentHex = 0xFF38BDF8,
        secondaryHex = 0xFF6366F1,
        emoji = "📊"
    ),
    DOT(
        id = "DOT",
        displayName = "Dot",
        roleLabel = "Minimal Pulse",
        tagline = "Compact status dot & low-distraction look",
        accentHex = 0xFF14B8A6,
        secondaryHex = 0xFF8B5CF6,
        emoji = "💠"
    ),
    NONE(
        id = "NONE",
        displayName = "None",
        roleLabel = "Disabled",
        tagline = "Hide floating assistant button across app",
        accentHex = 0xFF64748B,
        secondaryHex = 0xFF475569,
        emoji = "🚫",
        isEnabled = false
    );

    companion object {
        fun fromId(raw: String?): CompanionStyle =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: ALEX
    }
}

enum class HapticPattern(
    val id: String,
    val label: String,
    val description: String,
    val timingLabel: String
) {
    SINGLE("SINGLE", "Single Crisp Tap", "Quick tick on attendance mark", "15 ms"),
    DOUBLE("DOUBLE", "Double Pulse", "Distinct two-beat confirmation", "2 × 25 ms"),
    ALERT("ALERT", "Alert Buzz", "Longer pulse for warnings & errors", "120 ms");

    companion object {
        fun fromId(raw: String?): HapticPattern =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: SINGLE
    }
}

/** Only real actions implemented inside AttendX Nova are exposed here. */
enum class ShakeAction(
    val id: String,
    val label: String,
    val description: String
) {
    OPEN_MARK("OPEN_MARK", "Open Mark Attendance", "Jump directly to today's roll call"),
    OPEN_SCHEDULE("OPEN_SCHEDULE", "Open Timetable", "Switch to today's period schedule"),
    REFRESH_STATUS("REFRESH_STATUS", "Refresh Network Status", "Re-check device connectivity"),
    NONE("NONE", "Do Nothing", "Keep gesture sensor idle");

    companion object {
        fun fromId(raw: String?): ShakeAction =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: OPEN_MARK
    }
}

enum class AutoLogoutOption(val id: String, val label: String) {
    M5("5m", "5m"),
    M10("10m", "10m"),
    M15("15m", "15m"),
    M30("30m", "30m"),
    H1("1h", "1h"),
    NEVER("NEVER", "Never");

    companion object {
        fun fromId(raw: String?): AutoLogoutOption =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: NEVER
    }
}

enum class BackupReminderFrequency(
    val id: String,
    val label: String,
    val intervalMs: Long
) {
    DAILY("DAILY", "Daily", 24L * 60L * 60L * 1000L),
    WEEKLY("WEEKLY", "Weekly", 7L * 24L * 60L * 60L * 1000L),
    MONTHLY("MONTHLY", "Monthly", 30L * 24L * 60L * 60L * 1000L),
    NEVER("NEVER", "Never", 0L);

    fun isDue(lastBackupAtMs: Long, nowMs: Long): Boolean {
        if (this == NEVER) return false
        if (lastBackupAtMs <= 0L) return true
        return (nowMs - lastBackupAtMs) >= intervalMs
    }

    companion object {
        fun fromId(raw: String?): BackupReminderFrequency =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: NEVER
    }
}

enum class NotificationCapabilityState(val label: String) {
    ENABLED("Enabled"),
    DISABLED("Disabled"),
    PERMISSION_DENIED("Permission Denied"),
    UNAVAILABLE("Unavailable")
}

object NotificationStateResolver {
    fun resolve(
        userEnabled: Boolean,
        systemNotificationsEnabled: Boolean,
        requiresRuntimePermission: Boolean,
        runtimePermissionGranted: Boolean
    ): NotificationCapabilityState = when {
        !systemNotificationsEnabled && (!requiresRuntimePermission || runtimePermissionGranted) ->
            NotificationCapabilityState.DISABLED
        requiresRuntimePermission && !runtimePermissionGranted ->
            NotificationCapabilityState.PERMISSION_DENIED
        !userEnabled ->
            NotificationCapabilityState.DISABLED
        else ->
            NotificationCapabilityState.ENABLED
    }
}

/** Real measured local storage categories (UTF-8 preference payload bytes + actual file sizes). */
data class StorageCategoryItem(
    val id: String,
    val label: String,
    val detail: String,
    val bytes: Long,
    val colorHex: Long
)

data class StorageBreakdown(
    val categories: List<StorageCategoryItem> = emptyList(),
    val totalBytes: Long = 0L,
    val exportCacheBytes: Long = 0L,
    val exportCacheFileCount: Int = 0,
    val measuredAtMs: Long = 0L
)

object StorageCalculator {

    fun utf8Bytes(raw: String?): Long = raw?.toByteArray(Charsets.UTF_8)?.size?.toLong() ?: 0L

    fun directoryBytes(dir: File?): Pair<Long, Int> {
        if (dir == null || !dir.exists() || !dir.isDirectory) return 0L to 0
        var total = 0L
        var count = 0
        dir.walkTopDown().filter { it.isFile }.forEach { f ->
            total += f.length().coerceAtLeast(0L)
            count++
        }
        return total to count
    }

    fun buildBreakdown(
        studentsJson: String?,
        sessionsJson: String?,
        profileJson: String?,
        preferencesJson: String?,
        facultyJson: String?,
        periodsJson: String?,
        holidaysJson: String?,
        activitiesJson: String?,
        backupHistoryJson: String?,
        loginHistoryJson: String?,
        avatarFile: File?,
        exportCacheDir: File?,
        nowMs: Long = System.currentTimeMillis()
    ): StorageBreakdown {
        val studentsBytes = utf8Bytes(studentsJson)
        val sessionsBytes = utf8Bytes(sessionsJson)
        val profileSettingsBytes = utf8Bytes(profileJson) + utf8Bytes(preferencesJson) +
            (if (avatarFile != null && avatarFile.exists() && avatarFile.isFile) avatarFile.length().coerceAtLeast(0L) else 0L)
        val otherPrefsBytes = utf8Bytes(facultyJson) + utf8Bytes(periodsJson) + utf8Bytes(holidaysJson) +
            utf8Bytes(activitiesJson) + utf8Bytes(backupHistoryJson) + utf8Bytes(loginHistoryJson)
        val (cacheBytes, cacheCount) = directoryBytes(exportCacheDir)

        val items = listOf(
            StorageCategoryItem("students", "Students", "Roster & contact records (JSON)", studentsBytes, 0xFF8B5CF6),
            StorageCategoryItem("attendance", "Attendance", "Daily & period session logs (JSON)", sessionsBytes, 0xFF22C55E),
            StorageCategoryItem("profile", "Profile & Settings", "Preferences & local avatar photo", profileSettingsBytes, 0xFFEC4899),
            StorageCategoryItem("other", "Other Data", "Timetable, faculty, holidays & logs", otherPrefsBytes, 0xFF38BDF8),
            StorageCategoryItem("cache", "Export Cache", "$cacheCount temporary file(s) • Safe to clear", cacheBytes, 0xFFF59E0B)
        )
        return StorageBreakdown(
            categories = items,
            totalBytes = items.sumOf { it.bytes },
            exportCacheBytes = cacheBytes,
            exportCacheFileCount = cacheCount,
            measuredAtMs = nowMs
        )
    }

    /**
     * Strictly clears ONLY files inside the exports cache folder.
     * Refuses to touch anything outside [expectedCacheRoot].
     */
    fun clearExportCacheSafely(exportCacheDir: File, expectedCacheRoot: File): Long {
        if (!exportCacheDir.exists() || !exportCacheDir.isDirectory) return 0L
        val rootCanonical = runCatching { expectedCacheRoot.canonicalPath }.getOrNull() ?: return 0L
        val targetCanonical = runCatching { exportCacheDir.canonicalPath }.getOrNull() ?: return 0L
        if (!targetCanonical.startsWith(rootCanonical + File.separator) && targetCanonical != rootCanonical) {
            return 0L
        }
        var freed = 0L
        exportCacheDir.walkBottomUp().forEach { f ->
            if (f != exportCacheDir && f.isFile) {
                val len = f.length().coerceAtLeast(0L)
                if (f.delete()) freed += len
            }
        }
        return freed
    }

    fun formatByteSize(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe < 1024L -> "$safe B"
            safe < 1024L * 1024L -> "%.1f KB".format(safe / 1024.0)
            else -> "%.2f MB".format(safe / (1024.0 * 1024.0))
        }
    }
}

/** Pure-JVM accelerometer shake math with calibration offset and debounce. */
object ShakeDetectorMath {
    const val GRAVITY_MS2 = 9.80665f
    const val COOLDOWN_MS = 1800L

    fun magnitudeDeltaG(ax: Float, ay: Float, az: Float, baselineOffsetG: Float = 0f): Float {
        val mag = sqrt(ax * ax + ay * ay + az * az) / GRAVITY_MS2
        return abs(mag - 1f - baselineOffsetG)
    }

    /** Higher sensitivity [0f..1f] lowers the required spike threshold safely. */
    fun thresholdGForSensitivity(sensitivity: Float): Float {
        val clamped = sensitivity.coerceIn(0f, 1f)
        // Range: 2.2g (low sensitivity) .. 0.95g (high sensitivity)
        return 2.2f - (clamped * 1.25f)
    }

    fun shouldTrigger(
        deltaG: Float,
        sensitivity: Float,
        lastTriggerMs: Long,
        nowMs: Long
    ): Boolean {
        if (nowMs - lastTriggerMs < COOLDOWN_MS) return false
        return deltaG >= thresholdGForSensitivity(sensitivity)
    }
}

/** Display helper for unset Account fields. */
fun String.orEmDash(): String = trim().ifBlank { "—" }
