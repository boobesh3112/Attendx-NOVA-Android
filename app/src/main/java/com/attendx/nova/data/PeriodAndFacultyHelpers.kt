package com.attendx.nova.data

import com.attendx.nova.model.AppDestination
import com.attendx.nova.model.Faculty
import com.attendx.nova.model.Period
import com.attendx.nova.model.SecondaryRoute
import kotlin.math.floor

data class PeriodColorOption(
    val id: String,
    val label: String,
    val hex: String
)

/**
 * Curated period/subject color palette harmonious with AttendX Nova Dark, Light, and AMOLED themes.
 * Pure JVM (stores hex strings) so model, persistence, backup, and chart tests run without Android runtime.
 */
object PeriodPalette {
    const val DEFAULT_HEX = "#8B5CF6"

    val options: List<PeriodColorOption> = listOf(
        PeriodColorOption("violet", "Violet", "#8B5CF6"),
        PeriodColorOption("indigo", "Indigo", "#6366F1"),
        PeriodColorOption("sky", "Sky Blue", "#3B82F6"),
        PeriodColorOption("cyan", "Cyan", "#06B6D4"),
        PeriodColorOption("emerald", "Emerald", "#10B981"),
        PeriodColorOption("amber", "Amber", "#F59E0B"),
        PeriodColorOption("rose", "Rose", "#F43F5E"),
        PeriodColorOption("pink", "Orchid Pink", "#EC4899")
    )

    private val hexRegex = Regex("^#[0-9A-Fa-f]{6}$")

    fun normalizeHex(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        return if (hexRegex.matches(trimmed)) trimmed.uppercase() else DEFAULT_HEX
    }

    fun optionFor(raw: String?): PeriodColorOption {
        val normalized = normalizeHex(raw)
        return options.firstOrNull { it.hex.equals(normalized, ignoreCase = true) } ?: options.first()
    }

    fun toArgbLong(raw: String?): Long {
        val normalized = normalizeHex(raw).removePrefix("#")
        return 0xFF000000L or normalized.toLong(16)
    }
}

data class PeriodSyncResult(
    val periods: List<Period>,
    val affectedCount: Int
)

/**
 * Keeps timetable periods safe when a linked faculty record is renamed or removed.
 * Never deletes or blanks timetable data.
 */
object FacultyLinkSync {

    fun syncOnFacultyUpdated(periods: List<Period>, updatedFaculty: Faculty): PeriodSyncResult {
        var count = 0
        val updated = periods.map { p ->
            if (p.facultyId == updatedFaculty.id && p.facultyName != updatedFaculty.name) {
                count++
                p.copy(facultyName = updatedFaculty.name)
            } else {
                p
            }
        }
        return PeriodSyncResult(updated, count)
    }

    /**
     * Unlinks deleted faculty IDs while preserving the historical facultyName snapshot
     * so timetable periods remain intact and readable.
     */
    fun unlinkOnFacultyDeleted(periods: List<Period>, deletedFacultyId: String): PeriodSyncResult {
        var count = 0
        val updated = periods.map { p ->
            if (p.facultyId == deletedFacultyId) {
                count++
                p.copy(facultyId = "")
            } else {
                p
            }
        }
        return PeriodSyncResult(updated, count)
    }
}

data class FacultyDistributionSlice(
    val key: String,
    val facultyName: String,
    val secondaryLabel: String,
    val periodCount: Int,
    val exactPercent: Double,
    val roundedPercent: Int,
    val colorHex: String,
    val isLinkedToDirectory: Boolean
)

data class FacultyDistributionResult(
    val slices: List<FacultyDistributionSlice>,
    val totalAssignedPeriods: Int,
    val unassignedPeriodCount: Int,
    val measureLabel: String = "Assigned timetable periods"
)

/**
 * Pure-JVM Faculty Distribution calculator.
 * Measures assigned non-break timetable periods per faculty member (the existing verified local source).
 * Uses largest-remainder rounding so rounded integer percentages sum to 100% whenever total > 0.
 */
object FacultyDistributionCalculator {

    fun compute(
        periods: List<Period>,
        facultyDirectory: List<Faculty>
    ): FacultyDistributionResult {
        val directoryById = facultyDirectory.associateBy { it.id }
        val classPeriods = periods.filter { !it.isBreak }
        var unassigned = 0

        data class Bucket(
            val key: String,
            val name: String,
            val secondary: String,
            val isLinked: Boolean,
            val count: Int,
            val colorCounts: Map<String, Int>
        )

        val buckets = linkedMapOf<String, Bucket>()
        for (p in classPeriods) {
            val linkedFac = p.facultyId.takeIf { it.isNotBlank() }?.let { directoryById[it] }
            val rawName = (linkedFac?.name ?: p.facultyName).trim()
            if (rawName.isEmpty()) {
                unassigned++
                continue
            }
            val key = if (linkedFac != null) {
                "id:${linkedFac.id}"
            } else if (p.facultyId.isNotBlank()) {
                // Historical unlinked ID (faculty deleted after restore/migration)
                "name:${rawName.lowercase()}"
            } else {
                "name:${rawName.lowercase()}"
            }
            val secondary = linkedFac?.let { fac ->
                listOf(fac.staffCode, fac.department).filter { it.isNotBlank() }.joinToString(" • ")
            } ?: "Manual / unlinked"

            val color = PeriodPalette.normalizeHex(p.colorHex)
            val prev = buckets[key]
            if (prev == null) {
                buckets[key] = Bucket(
                    key = key,
                    name = rawName,
                    secondary = secondary,
                    isLinked = linkedFac != null,
                    count = 1,
                    colorCounts = mapOf(color to 1)
                )
            } else {
                val updatedColors = prev.colorCounts.toMutableMap()
                updatedColors[color] = (updatedColors[color] ?: 0) + 1
                buckets[key] = prev.copy(count = prev.count + 1, colorCounts = updatedColors)
            }
        }

        val sortedBuckets = buckets.values.sortedWith(
            compareByDescending<Bucket> { it.count }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
                .thenBy { it.key }
        )

        val total = sortedBuckets.sumOf { it.count }
        if (total == 0) {
            return FacultyDistributionResult(
                slices = emptyList(),
                totalAssignedPeriods = 0,
                unassignedPeriodCount = unassigned
            )
        }

        // Largest-remainder rounding guarantees sum(roundedPercent) == 100
        val exactPercents = sortedBuckets.map { (it.count.toDouble() / total.toDouble()) * 100.0 }
        val baseInts = exactPercents.map { floor(it).toInt() }.toMutableList()
        var remainder = 100 - baseInts.sum()
        val byFraction = exactPercents
            .mapIndexed { idx, exact -> idx to (exact - baseInts[idx]) }
            .sortedWith(compareByDescending<Pair<Int, Double>> { it.second }.thenBy { it.first })
        var cursor = 0
        while (remainder > 0 && byFraction.isNotEmpty()) {
            baseInts[byFraction[cursor % byFraction.size].first]++
            remainder--
            cursor++
        }

        // Assign distinct palette colors so adjacent/similar faculty entries stay distinguishable
        val usedColors = mutableSetOf<String>()
        val paletteHexes = PeriodPalette.options.map { it.hex }

        val slices = sortedBuckets.mapIndexed { idx, b ->
            val preferred = b.colorCounts.maxByOrNull { it.value }?.key
            val chosenColor = when {
                preferred != null && preferred !in usedColors -> preferred
                else -> paletteHexes.firstOrNull { it !in usedColors } ?: paletteHexes[idx % paletteHexes.size]
            }
            usedColors.add(chosenColor)
            FacultyDistributionSlice(
                key = b.key,
                facultyName = b.name,
                secondaryLabel = b.secondary,
                periodCount = b.count,
                exactPercent = exactPercents[idx],
                roundedPercent = baseInts[idx],
                colorHex = chosenColor,
                isLinkedToDirectory = b.isLinked
            )
        }

        return FacultyDistributionResult(
            slices = slices,
            totalAssignedPeriods = total,
            unassignedPeriodCount = unassigned
        )
    }
}

enum class BackNavigationResult {
    CLOSE_SECONDARY,
    RETURN_TO_HOME,
    EXIT_APP
}

/**
 * Shared pure-JVM navigation semantics for the 5-tab dock with the "More" pill.
 * Keeps More highlighted whenever the user navigates into Students, Faculty, or Reports.
 */
object NavigationHelper {
    private val moreChildRoutes = setOf(
        SecondaryRoute.STUDENTS,
        SecondaryRoute.FACULTY,
        SecondaryRoute.REPORTS
    )

    private val settingsChildRoutes = setOf(
        SecondaryRoute.SETTINGS_ACCOUNT,
        SecondaryRoute.SETTINGS_SECURITY,
        SecondaryRoute.SETTINGS_APPEARANCE,
        SecondaryRoute.SETTINGS_NOTIFICATIONS,
        SecondaryRoute.SETTINGS_AI_COMPANION,
        SecondaryRoute.SETTINGS_DATA_BACKUP,
        SecondaryRoute.SETTINGS_STORAGE,
        SecondaryRoute.SETTINGS_ABOUT
    )

    fun isMoreDestinationHighlighted(
        currentTab: AppDestination,
        secondaryRoute: SecondaryRoute
    ): Boolean = currentTab == AppDestination.MORE || secondaryRoute in moreChildRoutes

    fun isSettingsDestinationHighlighted(
        currentTab: AppDestination,
        secondaryRoute: SecondaryRoute
    ): Boolean = (currentTab == AppDestination.SETTINGS && (secondaryRoute == SecondaryRoute.NONE || secondaryRoute in settingsChildRoutes || secondaryRoute == SecondaryRoute.PRIVACY_POLICY || secondaryRoute == SecondaryRoute.TERMS_CONDITIONS)) ||
        secondaryRoute in settingsChildRoutes

    fun resolveBackNavigation(
        currentTab: AppDestination,
        secondaryRoute: SecondaryRoute
    ): BackNavigationResult = when {
        secondaryRoute != SecondaryRoute.NONE -> BackNavigationResult.CLOSE_SECONDARY
        currentTab != AppDestination.HOME -> BackNavigationResult.RETURN_TO_HOME
        else -> BackNavigationResult.EXIT_APP
    }
}
