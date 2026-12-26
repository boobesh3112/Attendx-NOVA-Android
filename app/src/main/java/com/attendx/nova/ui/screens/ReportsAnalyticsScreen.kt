package com.attendx.nova.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.data.AttendanceAnalytics
import com.attendx.nova.data.FacultyDistributionCalculator
import com.attendx.nova.model.ExportScope
import com.attendx.nova.model.SecondaryRoute
import com.attendx.nova.ui.components.ClassRadarChart
import com.attendx.nova.ui.components.EmptyStateCard
import com.attendx.nova.ui.components.FacultyDistributionPieChartCard
import com.attendx.nova.ui.components.GlassCard
import com.attendx.nova.ui.components.MetricTile
import com.attendx.nova.ui.components.PrimaryPillButton
import com.attendx.nova.ui.components.StatusPill
import com.attendx.nova.ui.components.TrendLineChart
import com.attendx.nova.ui.components.WeekdayBarChart
import com.attendx.nova.ui.components.blurScrollReveal
import com.attendx.nova.ui.components.rememberRevealRegistry
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.MonoNumericStyle
import com.attendx.nova.ui.theme.StatusAbsent
import com.attendx.nova.ui.theme.StatusLeave
import com.attendx.nova.ui.theme.StatusPresent
import com.attendx.nova.viewmodel.AttendXUiState
import java.time.DayOfWeek
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@Composable
fun ReportsAnalyticsScreen(
    state: AttendXUiState,
    onOpenSecondary: (SecondaryRoute) -> Unit,
    onBack: (() -> Unit)? = null,
    contentPadding: PaddingValues
) {
    val ext = LocalAttendXColors.current
    val reveal = rememberRevealRegistry("reports_analytics")
    var scope by remember { mutableStateOf(ExportScope.LAST_30_DAYS) }
    val facultyDistribution = remember(state.periods, state.faculty) {
        FacultyDistributionCalculator.compute(state.periods, state.faculty)
    }

    val filteredSessions = remember(state.sessions, scope) {
        AttendanceAnalytics.filterSessionsByScope(state.sessions, scope)
    }
    val daySeries = remember(filteredSessions) {
        AttendanceAnalytics.computeDaySeries(filteredSessions)
    }
    val studentStats = remember(state.students, filteredSessions) {
        AttendanceAnalytics.computeStudentStats(state.students, filteredSessions)
    }
    val avgPct = remember(daySeries) { AttendanceAnalytics.computeOverallPercentage(daySeries) }
    val totalPresent = remember(daySeries) { daySeries.sumOf { it.attended } }
    val totalAbsent = remember(daySeries) { daySeries.sumOf { it.absent } }

    val bestDay = remember(daySeries) { daySeries.filter { it.percentage != null }.maxByOrNull { it.percentage!! } }
    val worstDay = remember(daySeries) { daySeries.filter { it.percentage != null }.minByOrNull { it.percentage!! } }

    val topPerformers = remember(studentStats) {
        studentStats.filter { it.percentage != null }.sortedByDescending { it.percentage }.take(3)
    }
    val lowAttendance = remember(studentStats, state.preferences.lowAttendanceThreshold) {
        studentStats.filter {
            val p = it.percentage
            p != null && p < state.preferences.lowAttendanceThreshold
        }.sortedBy { it.percentage }
    }

    val weekdayItems = remember(daySeries) {
        val labels = listOf(
            DayOfWeek.MONDAY to "Mon",
            DayOfWeek.TUESDAY to "Tue",
            DayOfWeek.WEDNESDAY to "Wed",
            DayOfWeek.THURSDAY to "Thu",
            DayOfWeek.FRIDAY to "Fri",
            DayOfWeek.SATURDAY to "Sat"
        )
        labels.map { (day, lbl) ->
            val matching = daySeries.filter { it.date.dayOfWeek == day }
            Triple(lbl, matching.sumOf { it.attended }, matching.sumOf { it.absent })
        }
    }

    LazyColumn(
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        item(key = "rep_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .blurScrollReveal("rep_header", 0, reveal),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Navigate back",
                                tint = ext.textPrimary
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Analytics", style = MaterialTheme.typography.headlineLarge, color = ext.textPrimary)
                        Text("${state.profile.classLabel} • Insights", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                    }
                }
                PrimaryPillButton(
                    text = "Export",
                    icon = Icons.Rounded.Download,
                    onClick = { onOpenSecondary(SecondaryRoute.EXPORT) }
                )
            }
        }

        // Quick Links to Calendar & Export Center
        item(key = "rep_quick_links") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .blurScrollReveal("rep_quick_links", 1, reveal)
            ) {
                GlassCard(modifier = Modifier.weight(1f), onClick = { onOpenSecondary(SecondaryRoute.CALENDAR) }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = ext.accent)
                        Column {
                            Text("Calendar", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                            Text("Day-by-day view", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                        }
                    }
                }
                GlassCard(modifier = Modifier.weight(1f), onClick = { onOpenSecondary(SecondaryRoute.EXPORT) }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Download, contentDescription = null, tint = StatusPresent)
                        Column {
                            Text("Export Center", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                            Text("PDF, CSV & JSON", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                        }
                    }
                }
            }
        }

        // Time Filter Chips
        item(key = "rep_scope_chips") {
            Row(
                modifier = Modifier
                    .blurScrollReveal("rep_scope_chips", 2, reveal)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(ExportScope.LAST_7_DAYS, ExportScope.THIS_MONTH, ExportScope.LAST_30_DAYS, ExportScope.ALL_TIME).forEach { opt ->
                    FilterChip(
                        selected = scope == opt,
                        onClick = { scope = opt },
                        label = { Text(opt.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ext.accentContainer,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        if (daySeries.isEmpty()) {
            item(key = "rep_empty") {
                Box(modifier = Modifier.blurScrollReveal("rep_empty", 3, reveal)) {
                    EmptyStateCard(
                        icon = Icons.Rounded.BarChart,
                        title = "No attendance data in this period",
                        message = "Mark attendance sessions or choose a wider date range to unlock trends, rankings, and alerts."
                    )
                }
            }
            item(key = "rep_faculty_dist_empty") {
                FacultyDistributionPieChartCard(
                    result = facultyDistribution,
                    modifier = Modifier.blurScrollReveal("rep_faculty_dist_empty", 4, reveal)
                )
            }
        } else {
            // 4 KPI Tiles
            item(key = "rep_kpis") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.blurScrollReveal("rep_kpis", 3, reveal)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricTile(
                            label = "Avg Attendance",
                            value = avgPct?.let { "%.1f%%".format(it) } ?: "—",
                            subtitle = "Target: ${state.preferences.lowAttendanceThreshold}%",
                            icon = Icons.Rounded.TrendingUp,
                            accentColor = if ((avgPct ?: 0f) >= state.preferences.lowAttendanceThreshold) StatusPresent else StatusAbsent,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "Total Days",
                            value = "${daySeries.size}",
                            subtitle = "Working days logged",
                            icon = Icons.Rounded.CalendarMonth,
                            accentColor = ext.accent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricTile(
                            label = "Present / OD",
                            value = "$totalPresent",
                            subtitle = "Student-sessions",
                            icon = Icons.Rounded.CheckCircle,
                            accentColor = StatusPresent,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "Absent",
                            value = "$totalAbsent",
                            subtitle = if (totalPresent + totalAbsent > 0) "%.1f%% absence".format(totalAbsent * 100f / (totalPresent + totalAbsent)) else "No logs",
                            icon = Icons.Rounded.Cancel,
                            accentColor = StatusAbsent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Trend Line Chart
            item(key = "rep_trend") {
                GlassCard(modifier = Modifier.blurScrollReveal("rep_trend", 4, reveal)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Attendance Trend", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                        StatusPill(text = "Target ${state.preferences.lowAttendanceThreshold}%", color = StatusLeave)
                    }
                    Spacer(Modifier.height(10.dp))
                    TrendLineChart(
                        values = daySeries.map { it.percentage ?: 0f },
                        labels = daySeries.map { it.date.format(DateTimeFormatter.ofPattern("d MMM")) },
                        thresholdPercent = state.preferences.lowAttendanceThreshold.toFloat()
                    )
                }
            }

            // Weekday Breakdown
            item(key = "rep_weekday") {
                GlassCard(modifier = Modifier.blurScrollReveal("rep_weekday", 5, reveal)) {
                    Text("Daily Breakdown", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                    Text("Present vs Absent by weekday", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                    Spacer(Modifier.height(14.dp))
                    WeekdayBarChart(items = weekdayItems)
                }
            }

            // Best & Worst Day
            if (bestDay != null && worstDay != null) {
                item(key = "rep_best_worst") {
                    val fmt = DateTimeFormatter.ofPattern("EEE, MMM dd")
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .blurScrollReveal("rep_best_worst", 5, reveal)
                    ) {
                        GlassCard(modifier = Modifier.weight(1f), borderColor = StatusPresent.copy(alpha = 0.45f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = StatusPresent, modifier = Modifier.size(16.dp))
                                Text("Best Day", style = MaterialTheme.typography.labelSmall, color = StatusPresent)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(bestDay.date.format(fmt), style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                            Text("%.1f%% • ${bestDay.attended}/${bestDay.totalMarked}".format(bestDay.percentage ?: 0f), style = MonoNumericStyle.copy(fontSize = 12.sp), color = StatusPresent)
                        }
                        GlassCard(modifier = Modifier.weight(1f), borderColor = StatusAbsent.copy(alpha = 0.45f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.TrendingDown, contentDescription = null, tint = StatusAbsent, modifier = Modifier.size(16.dp))
                                Text("Lowest Day", style = MaterialTheme.typography.labelSmall, color = StatusAbsent)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(worstDay.date.format(fmt), style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                            Text("%.1f%% • ${worstDay.attended}/${worstDay.totalMarked}".format(worstDay.percentage ?: 0f), style = MonoNumericStyle.copy(fontSize = 12.sp), color = StatusAbsent)
                        }
                    }
                }
            }

            // Top Performers
            if (topPerformers.isNotEmpty()) {
                item(key = "rep_top_performers") {
                    GlassCard(modifier = Modifier.blurScrollReveal("rep_top_performers", 5, reveal)) {
                        Text("Top Performers", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                        Spacer(Modifier.height(8.dp))
                        topPerformers.forEachIndexed { idx, s ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    StatusPill(text = "#${idx + 1}", color = if (idx == 0) StatusLeave else ext.accent)
                                    Column {
                                        Text(s.student.name, style = MaterialTheme.typography.titleSmall, color = ext.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(s.student.rollNumber, style = MonoNumericStyle.copy(fontSize = 11.sp), color = ext.textSecondary)
                                    }
                                }
                                StatusPill(text = "%.1f%%".format(s.percentage ?: 0f), color = StatusPresent)
                            }
                        }
                    }
                }
            }

            // Low Attendance Alerts
            if (lowAttendance.isNotEmpty()) {
                item(key = "rep_low_alerts") {
                    GlassCard(
                        borderColor = StatusAbsent.copy(alpha = 0.45f),
                        modifier = Modifier.blurScrollReveal("rep_low_alerts", 5, reveal)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StatusAbsent, modifier = Modifier.size(18.dp))
                                Text("Low Attendance Alert", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                            }
                            StatusPill(text = "${lowAttendance.size} below ${state.preferences.lowAttendanceThreshold}%", color = StatusAbsent)
                        }
                        Spacer(Modifier.height(8.dp))
                        lowAttendance.forEach { s ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(s.student.name, style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                                    Text(
                                        "Needs ${s.classesNeededFor(state.preferences.lowAttendanceThreshold)} consecutive class(es)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.textSecondary
                                    )
                                }
                                Text(
                                    "%.1f%%".format(s.percentage ?: 0f),
                                    style = MonoNumericStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                                    color = StatusAbsent
                                )
                            }
                        }
                    }
                }
            }

            // Class Performance Radar
            item(key = "rep_radar") {
                val scores = weekdayItems.map { (lbl, att, abs) ->
                    val tot = att + abs
                    lbl to (if (tot == 0) 0.2f else att.toFloat() / tot.toFloat())
                }
                GlassCard(modifier = Modifier.blurScrollReveal("rep_radar", 5, reveal)) {
                    Text("Weekday Balance Radar", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                    Text("Relative attendance stability across Monday–Saturday", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                    Spacer(Modifier.height(10.dp))
                    ClassRadarChart(axes = scores)
                }
            }

            // Faculty Distribution Pie Chart (assigned timetable periods; honest empty state if none)
            item(key = "rep_faculty_dist") {
                FacultyDistributionPieChartCard(
                    result = facultyDistribution,
                    modifier = Modifier.blurScrollReveal("rep_faculty_dist", 5, reveal)
                )
            }

            // Compact Monthly Attendance Heatmap
            item(key = "rep_heatmap") {
                val targetMonth = remember(daySeries) {
                    daySeries.lastOrNull()?.date?.let { YearMonth.from(it) } ?: YearMonth.now()
                }
                val dayPctMap = remember(state.sessions, targetMonth) {
                    AttendanceAnalytics.computeDaySeries(state.sessions)
                        .filter { YearMonth.from(it.date) == targetMonth }
                        .associate { it.date.dayOfMonth to it.percentage }
                }
                val firstDayOffset = targetMonth.atDay(1).dayOfWeek.value - 1 // Mon=0..Sun=6
                val totalDays = targetMonth.lengthOfMonth()
                val cells = List(firstDayOffset) { null } + (1..totalDays).toList()
                val rows = cells.chunked(7)
                GlassCard(modifier = Modifier.blurScrollReveal("rep_heatmap", 5, reveal)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Monthly Heatmap", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                        Text(
                            targetMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.accent
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                            Text(
                                d,
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.textSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        rows.forEach { week ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                for (i in 0 until 7) {
                                    val dayNum = week.getOrNull(i)
                                    if (dayNum == null) {
                                        Spacer(modifier = Modifier.weight(1f).aspectRatio(1.2f))
                                    } else {
                                        val pct = dayPctMap[dayNum]
                                        val cellColor = when {
                                            pct == null -> ext.subtleFill
                                            pct >= 90f -> StatusPresent.copy(alpha = 0.85f)
                                            pct >= state.preferences.lowAttendanceThreshold -> ext.accent.copy(alpha = 0.72f)
                                            else -> StatusAbsent.copy(alpha = 0.8f)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1.2f)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(cellColor),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                "$dayNum",
                                                style = MonoNumericStyle.copy(fontSize = 10.sp),
                                                color = if (pct != null) Color.White else ext.textSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        HeatmapLegendDot(StatusPresent.copy(alpha = 0.85f), "90%+")
                        HeatmapLegendDot(ext.accent.copy(alpha = 0.72f), "${state.preferences.lowAttendanceThreshold}–89%")
                        HeatmapLegendDot(StatusAbsent.copy(alpha = 0.8f), "<${state.preferences.lowAttendanceThreshold}%")
                        HeatmapLegendDot(ext.subtleFill, "No log")
                    }
                }
            }
        }
    }
}

@Composable
private fun HeatmapLegendDot(color: Color, label: String) {
    val ext = LocalAttendXColors.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color)
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = ext.textSecondary)
    }
}
