package com.attendx.nova.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.R
import com.attendx.nova.data.AttendanceAnalytics
import com.attendx.nova.model.AppDestination
import com.attendx.nova.model.ClassProfile
import com.attendx.nova.model.ExportScope
import com.attendx.nova.model.Period
import com.attendx.nova.model.SecondaryRoute
import com.attendx.nova.ui.components.AttendanceDonutChart
import com.attendx.nova.ui.components.GlassCard
import com.attendx.nova.ui.components.MetricTile
import com.attendx.nova.ui.components.PrimaryPillButton
import com.attendx.nova.ui.components.ProgressBarTrack
import com.attendx.nova.ui.components.StatusPill
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.MonoNumericStyle
import com.attendx.nova.ui.theme.StatusAbsent
import com.attendx.nova.ui.theme.StatusHoliday
import com.attendx.nova.ui.theme.StatusLeave
import com.attendx.nova.ui.theme.StatusOnDuty
import com.attendx.nova.ui.theme.StatusPresent
import com.attendx.nova.viewmodel.AttendXUiState
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeDashboardScreen(
    state: AttendXUiState,
    onNavigateTab: (AppDestination) -> Unit,
    onOpenSecondary: (SecondaryRoute) -> Unit,
    onUpdateProfile: (ClassProfile) -> Unit,
    onLoadSampleClass: () -> Unit,
    onMarkPeriod: (String) -> Unit = { _ -> onNavigateTab(AppDestination.MARK) },
    contentPadding: PaddingValues
) {
    val ext = LocalAttendXColors.current
    val context = LocalContext.current

    // Real ticking local clock updating every second
    var nowTime by remember { mutableStateOf(LocalTime.now()) }
    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L)
            nowTime = LocalTime.now()
            val d = LocalDate.now()
            if (d != today) today = d
        }
    }

    val todayIso = today.toString()
    val greeting = when (nowTime.hour) {
        in 5..11 -> "Good Morning"
        in 12..16 -> "Good Afternoon"
        else -> "Good Evening"
    }

    val todayHoliday = state.holidays.firstOrNull { it.dateIso == todayIso }
    val upcomingHoliday = state.holidays
        .filter { (AttendanceAnalytics.parseDate(it.dateIso) ?: LocalDate.MIN) >= today }
        .minByOrNull { it.dateIso }

    val todayPeriods = remember(state.periods, today) {
        state.periods.filter { it.dayOfWeek == today.dayOfWeek.value && !it.isBreak }
            .sortedBy { it.startMinutes }
    }
    val currentPeriod = todayPeriods.firstOrNull { it.isActiveNow(nowTime) }
    val nextPeriod = todayPeriods.firstOrNull { !it.isCompleted(nowTime) }
    val completedPeriods = todayPeriods.count { it.isCompleted(nowTime) }
    val remainingPeriods = (todayPeriods.size - completedPeriods).coerceAtLeast(0)

    val todaySession = state.sessions.firstOrNull { it.dateIso == todayIso && it.periodId == "daily" }
    val daySeries = remember(state.sessions) { AttendanceAnalytics.computeDaySeries(state.sessions) }
    val avg30Day = remember(daySeries, today) {
        val last30 = daySeries.filter { !it.date.isBefore(today.minusDays(29)) }
        AttendanceAnalytics.computeOverallPercentage(last30)
    }
    val weeklyAvg = remember(state.sessions, today) {
        val filtered = AttendanceAnalytics.filterSessionsByScope(state.sessions, ExportScope.LAST_7_DAYS, today)
        AttendanceAnalytics.computeOverallPercentage(AttendanceAnalytics.computeDaySeries(filtered))
    }
    val monthlyAvg = remember(state.sessions, today) {
        val filtered = AttendanceAnalytics.filterSessionsByScope(state.sessions, ExportScope.THIS_MONTH, today)
        AttendanceAnalytics.computeOverallPercentage(AttendanceAnalytics.computeDaySeries(filtered))
    }
    val monthlyBuckets = remember(daySeries) {
        daySeries
            .groupBy { YearMonth.from(it.date) }
            .toSortedMap()
            .map { (ym, pts) ->
                ym to (AttendanceAnalytics.computeOverallPercentage(pts) ?: 0f)
            }
    }
    val overallAvg = remember(daySeries) { AttendanceAnalytics.computeOverallPercentage(daySeries) }
    val bestMonth = monthlyBuckets.maxByOrNull { it.second }
    val lowestMonth = monthlyBuckets.minByOrNull { it.second }

    val streak = remember(state.sessions, today) { AttendanceAnalytics.computeLoggingStreak(state.sessions, today) }
    val studentStats = remember(state.students, state.sessions) {
        AttendanceAnalytics.computeStudentStats(state.students, state.sessions)
    }
    val lowAttendance = remember(studentStats, state.preferences.lowAttendanceThreshold) {
        studentStats.filter {
            val p = it.percentage
            p != null && p < state.preferences.lowAttendanceThreshold
        }.sortedBy { it.percentage }
    }

    var showEditProfile by remember { mutableStateOf(false) }
    var showNotifications by remember { mutableStateOf(false) }
    var showStorageStatus by remember { mutableStateOf(false) }
    var selectedPeriodForSheet by remember { mutableStateOf<Period?>(null) }

    val clockFormatter = remember { DateTimeFormatter.ofPattern("hh:mm:ss a") }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, MMM dd yyyy") }
    val monthFormatter = remember { DateTimeFormatter.ofPattern("MMM yy") }

    LazyColumn(
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        // Header Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Image(
                        painter = painterResource(R.drawable.attendx_logo),
                        contentDescription = stringResource(R.string.cd_attendx_logo),
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Text(
                        text = "Dashboard",
                        style = MaterialTheme.typography.headlineLarge,
                        color = ext.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable { showStorageStatus = true }
                            .testTag("dashboard_status_pill")
                    ) {
                        StatusPill(text = "Local-Only", color = StatusPresent, leadingDot = true)
                    }
                }
                Row {
                    IconButton(
                        onClick = { showEditProfile = true },
                        modifier = Modifier.testTag("dashboard_edit_profile_button")
                    ) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.cd_edit_profile),
                            tint = ext.textPrimary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { showNotifications = true },
                            modifier = Modifier.testTag("dashboard_notifications_button")
                        ) {
                            Icon(
                                Icons.Rounded.Notifications,
                                contentDescription = stringResource(R.string.cd_notifications),
                                tint = ext.textPrimary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        if (lowAttendance.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 8.dp, end = 8.dp)
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(StatusAbsent)
                            )
                        }
                    }
                }
            }
        }

        // Greeting & Class Card
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(ext.accentContainer)
                            .border(2.dp, ext.accent, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = state.profile.repName.firstOrNull()?.uppercase() ?: "A",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = greeting,
                            style = MaterialTheme.typography.titleLarge,
                            color = ext.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${state.profile.repName} • ClassRep",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ext.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = state.profile.classLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    StatusPill(
                        text = today.format(DateTimeFormatter.ofPattern("MMM dd")),
                        color = ext.accent
                    )
                }
            }
        }

        // Live Status Card (real ticking clock + honest local-only pill)
        item {
            GlassCard(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                onClick = { showStorageStatus = true }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(ext.accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.AccessTime, contentDescription = null, tint = ext.accent, modifier = Modifier.size(20.dp))
                        }
                        Column {
                            Text(
                                text = nowTime.format(clockFormatter),
                                style = MonoNumericStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                                color = ext.textPrimary
                            )
                            Text(
                                text = today.format(dateFormatter),
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textSecondary
                            )
                        }
                    }
                    StatusPill(
                        text = when {
                            todayHoliday != null -> "Holiday"
                            currentPeriod != null -> "${currentPeriod.label} Live"
                            else -> "Offline Ready"
                        },
                        color = when {
                            todayHoliday != null -> StatusHoliday
                            currentPeriod != null -> StatusPresent
                            else -> ext.accent
                        },
                        leadingDot = true
                    )
                }
            }
        }

        // Optional onboarding nudge when empty
        if (state.students.isEmpty()) {
            item {
                GlassCard(borderColor = ext.accent.copy(alpha = 0.55f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ext.accent)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Your roster is empty", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                            Text("Add students manually or load a sample class to preview analytics, timetable & reports.", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PrimaryPillButton(
                            text = "Add Students",
                            icon = Icons.Rounded.People,
                            onClick = { onOpenSecondary(SecondaryRoute.STUDENTS) },
                            modifier = Modifier.weight(1f)
                        )
                        PrimaryPillButton(
                            text = "Sample Class",
                            icon = Icons.Rounded.AutoAwesome,
                            containerColor = ext.subtleFill,
                            contentColor = ext.textPrimary,
                            onClick = onLoadSampleClass,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Current Class / Holiday Banner (tapping opens Current Class Details Bottom Sheet)
        item {
            if (todayHoliday != null) {
                GlassCard(
                    borderColor = StatusHoliday.copy(alpha = 0.55f),
                    onClick = { onOpenSecondary(SecondaryRoute.HOLIDAYS) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(text = todayHoliday.type.label, color = StatusHoliday, icon = Icons.Rounded.Celebration)
                        Text(todayHoliday.dateIso, style = MonoNumericStyle.copy(fontSize = 12.sp), color = ext.textSecondary)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(todayHoliday.name, style = MaterialTheme.typography.headlineMedium, color = ext.textPrimary)
                    Text(
                        todayHoliday.description.ifBlank { "Classes suspended today • Check calendar for schedule." },
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("View Holiday Calendar", style = MaterialTheme.typography.labelLarge, color = ext.accent)
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = ext.accent, modifier = Modifier.size(16.dp))
                    }
                }
            } else {
                val targetPeriod = currentPeriod ?: nextPeriod
                GlassCard(
                    borderColor = if (currentPeriod != null) StatusPresent.copy(alpha = 0.45f) else ext.glassBorder,
                    onClick = {
                        if (targetPeriod != null) {
                            selectedPeriodForSheet = targetPeriod
                        } else {
                            onNavigateTab(AppDestination.SCHEDULE)
                        }
                    },
                    modifier = Modifier.testTag("dashboard_current_class_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = ext.accent, modifier = Modifier.size(16.dp))
                            Text("CURRENT CLASS", style = MaterialTheme.typography.labelSmall, color = ext.textSecondary)
                        }
                        if (currentPeriod != null) {
                            StatusPill(text = "In Progress • ${currentPeriod.remainingMinutes(nowTime)}m left", color = StatusPresent, leadingDot = true)
                        } else {
                            StatusPill(
                                text = if (todayPeriods.isEmpty()) "No Schedule" else "Between Classes",
                                color = ext.accent
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (currentPeriod != null) {
                        Text(
                            "${currentPeriod.label} • ${currentPeriod.subject}",
                            style = MaterialTheme.typography.titleLarge,
                            color = ext.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "${currentPeriod.facultyName.ifBlank { "Faculty unassigned" }} • ${currentPeriod.room.ifBlank { "Room TBD" }} • ${currentPeriod.startTimeFormatted}–${currentPeriod.endTimeFormatted}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary
                        )
                        Spacer(Modifier.height(10.dp))
                        ProgressBarTrack(progress = currentPeriod.progress(nowTime), color = StatusPresent)
                        Spacer(Modifier.height(6.dp))
                        Text("Tap for class details, faculty contact & mark attendance", style = MaterialTheme.typography.labelSmall, color = ext.accent)
                    } else if (todayPeriods.isNotEmpty()) {
                        Text(
                            if (nextPeriod != null) "Next: ${nextPeriod.label} • ${nextPeriod.subject}" else "All classes completed for today",
                            style = MaterialTheme.typography.titleMedium,
                            color = ext.textPrimary
                        )
                        Text(
                            "$completedPeriods completed • $remainingPeriods remaining${if (nextPeriod != null) " • Tap for details" else ""}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary
                        )
                    } else {
                        Text("No periods scheduled today", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                        Text("Tap to build your weekly timetable.", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                    }
                }
            }
        }

        // Primary Summary 2x2 Grid + 30-Day Avg Progress Bar
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Today's Summary", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        label = "Total Students",
                        value = "${state.students.size}",
                        subtitle = "Roster strength",
                        icon = Icons.Rounded.Groups,
                        accentColor = ext.accent,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenSecondary(SecondaryRoute.STUDENTS) }
                    )
                    MetricTile(
                        label = "Present / OD",
                        value = "${todaySession?.attendedCount ?: 0}",
                        subtitle = if (todaySession != null) "${todaySession.markedCount} marked today" else "Not marked yet",
                        icon = Icons.Rounded.CheckCircle,
                        accentColor = StatusPresent,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateTab(AppDestination.MARK) }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        label = "Absent",
                        value = "${todaySession?.absentCount ?: 0}",
                        subtitle = "Leave: ${todaySession?.leaveCount ?: 0}",
                        icon = Icons.Rounded.Cancel,
                        accentColor = StatusAbsent,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateTab(AppDestination.MARK) }
                    )
                    MetricTile(
                        label = "30-Day Avg",
                        value = avg30Day?.let { "%.0f%%".format(it) } ?: "—",
                        subtitle = "${daySeries.size} days logged",
                        icon = Icons.Rounded.TrendingUp,
                        accentColor = StatusLeave,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateTab(AppDestination.REPORTS) }
                    )
                }
                GlassCard(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("30-Day Target Progress", style = MaterialTheme.typography.labelLarge, color = ext.textPrimary)
                        Text(
                            text = "${avg30Day?.let { "%.1f%%".format(it) } ?: "—"} / ${state.preferences.lowAttendanceThreshold}% goal",
                            style = MonoNumericStyle.copy(fontSize = 12.sp),
                            color = if ((avg30Day ?: 0f) >= state.preferences.lowAttendanceThreshold) StatusPresent else StatusLeave
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    ProgressBarTrack(
                        progress = ((avg30Day ?: 0f) / 100f).coerceIn(0f, 1f),
                        color = if ((avg30Day ?: 0f) >= state.preferences.lowAttendanceThreshold) StatusPresent else StatusLeave
                    )
                }
            }
        }

        // Weekly Attendance & Monthly Average Split Cards
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile(
                    label = "Weekly (7d)",
                    value = weeklyAvg?.let { "%.1f%%".format(it) } ?: "—",
                    subtitle = "Last 7 calendar days",
                    icon = Icons.Rounded.CalendarMonth,
                    accentColor = StatusOnDuty,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateTab(AppDestination.REPORTS) }
                )
                MetricTile(
                    label = "This Month",
                    value = monthlyAvg?.let { "%.1f%%".format(it) } ?: "—",
                    subtitle = today.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
                    icon = Icons.Rounded.BarChart,
                    accentColor = StatusPresent,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateTab(AppDestination.REPORTS) }
                )
            }
        }

        // Today's Schedule Compact Card
        if (todayPeriods.isNotEmpty() && todayHoliday == null) {
            item {
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Today's Schedule", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                        StatusPill(
                            text = "$completedPeriods done • $remainingPeriods left",
                            color = ext.accent
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    todayPeriods.forEachIndexed { idx, p ->
                        if (idx > 0) {
                            HorizontalDivider(
                                color = ext.glassBorder.copy(alpha = 0.4f),
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                        }
                        val active = p.isActiveNow(nowTime)
                        val done = p.isCompleted(nowTime)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) StatusPresent.copy(alpha = 0.12f) else Color.Transparent)
                                .clickable { selectedPeriodForSheet = p }
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = p.label,
                                    style = MonoNumericStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                    color = if (active) StatusPresent else if (done) ext.textSecondary else ext.accent,
                                    modifier = Modifier.width(30.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = p.subject,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (done && !active) ext.textSecondary else ext.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${p.startTimeFormatted}–${p.endTimeFormatted}${if (p.room.isNotBlank()) " • ${p.room}" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Text(
                                text = when {
                                    active -> "LIVE"
                                    done -> "Done"
                                    else -> "Upcoming"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) StatusPresent else ext.textSecondary
                            )
                        }
                    }
                }
            }
        }

        // Streak & Today's Distribution Donut
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    AttendanceDonutChart(
                        present = todaySession?.presentCount ?: 0,
                        absent = todaySession?.absentCount ?: 0,
                        onDuty = todaySession?.onDutyCount ?: 0,
                        leave = todaySession?.leaveCount ?: 0,
                        size = 104.dp
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Today's Distribution", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                        LegendRow("Present", todaySession?.presentCount ?: 0, StatusPresent)
                        LegendRow("On Duty", todaySession?.onDutyCount ?: 0, StatusOnDuty)
                        LegendRow("Absent", todaySession?.absentCount ?: 0, StatusAbsent)
                        Spacer(Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = StatusLeave, modifier = Modifier.size(16.dp))
                            Text(
                                "$streak-day logging streak",
                                style = MaterialTheme.typography.labelMedium,
                                color = StatusLeave
                            )
                        }
                    }
                }
            }
        }

        // Monthly Timeline Card (real aggregated buckets)
        if (monthlyBuckets.isNotEmpty()) {
            item {
                GlassCard {
                    Text("Monthly Timeline", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Overall", style = MaterialTheme.typography.labelSmall, color = ext.textSecondary)
                            Text(overallAvg?.let { "%.1f%%".format(it) } ?: "—", style = MonoNumericStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold), color = ext.accent)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Best", style = MaterialTheme.typography.labelSmall, color = ext.textSecondary)
                            Text(bestMonth?.let { "${it.first.format(monthFormatter)} ${"%.0f%%".format(it.second)}" } ?: "—", style = MonoNumericStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), color = StatusPresent)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Lowest", style = MaterialTheme.typography.labelSmall, color = ext.textSecondary)
                            Text(lowestMonth?.let { "${it.first.format(monthFormatter)} ${"%.0f%%".format(it.second)}" } ?: "—", style = MonoNumericStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), color = StatusLeave)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(monthlyBuckets) { (ym, pct) ->
                            val color = when {
                                pct >= state.preferences.lowAttendanceThreshold -> StatusPresent
                                pct >= 60f -> StatusLeave
                                else -> StatusAbsent
                            }
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(color.copy(alpha = 0.14f))
                                    .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(ym.format(monthFormatter), style = MaterialTheme.typography.labelSmall, color = ext.textSecondary)
                                Text("${"%.0f%%".format(pct)}", style = MonoNumericStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold), color = color)
                            }
                        }
                    }
                }
            }
        }

        // Day Progress & Daily Quote
        item {
            GlassCard {
                val startMin = todayPeriods.firstOrNull()?.startMinutes ?: (8 * 60 + 40)
                val endMin = todayPeriods.lastOrNull()?.endMinutes ?: (16 * 60)
                val nowMin = nowTime.hour * 60 + nowTime.minute
                val dayProgress = if (endMin <= startMin) 0f else ((nowMin - startMin).toFloat() / (endMin - startMin).toFloat()).coerceIn(0f, 1f)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Day Progress", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                    Text("${(dayProgress * 100).toInt()}%", style = MonoNumericStyle.copy(fontSize = 13.sp), color = ext.accent)
                }
                Spacer(Modifier.height(8.dp))
                ProgressBarTrack(progress = dayProgress, color = ext.accent)
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(Period.formatMinutes(startMin), style = MonoNumericStyle.copy(fontSize = 11.sp), color = ext.textSecondary)
                    Text("$completedPeriods done • $remainingPeriods left", style = MaterialTheme.typography.labelSmall, color = ext.textSecondary)
                    Text(Period.formatMinutes(endMin), style = MonoNumericStyle.copy(fontSize = 11.sp), color = ext.textSecondary)
                }
                Spacer(Modifier.height(10.dp))
                val dailyQuotes = listOf(
                    "\"Consistency builds momentum — one roll call at a time.\"",
                    "\"Small daily records become clear semester insights.\"",
                    "\"Every student accounted for strengthens the whole class.\"",
                    "\"Stay ahead of the 75% mark with calm, daily tracking.\""
                )
                val quote = dailyQuotes[today.dayOfYear % dailyQuotes.size]
                Text(quote, style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
            }
        }

        // Honest Local Readiness & Security Status Card
        item {
            val hasRecentBackup = state.preferences.lastBackupAtMs > 0L &&
                (System.currentTimeMillis() - state.preferences.lastBackupAtMs) < 14L * 86_400_000L
            val activeChecks = 1 + (if (hasRecentBackup) 1 else 0)
            val backupLabel = formatBackupTimestamp(state.preferences.lastBackupAtMs)
            GlassCard(onClick = { onNavigateTab(AppDestination.SETTINGS) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = StatusPresent, modifier = Modifier.size(20.dp))
                        Text("Local Security Readiness", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                    }
                    StatusPill(text = "$activeChecks / 2 active", color = if (hasRecentBackup) StatusPresent else StatusLeave)
                }
                Spacer(Modifier.height(8.dp))
                SecurityCheckRow(label = "App-Private Local Storage", badge = "Active", color = StatusPresent)
                SecurityCheckRow(label = "Portable JSON Backup ($backupLabel)", badge = if (hasRecentBackup) "Recent" else "Recommended", color = if (hasRecentBackup) StatusPresent else StatusLeave)
                SecurityCheckRow(label = "PIN / Biometric App Lock", badge = "Deferred", color = ext.textSecondary)
                SecurityCheckRow(label = "Cloud Sync / Account Auth", badge = "Deferred", color = ext.textSecondary)
            }
        }

        // Smart Insights (derived strictly from real repository stats)
        if (studentStats.any { it.totalMarked > 0 }) {
            item {
                val perfectCount = studentStats.count { it.percentage != null && it.percentage!! >= 99.9f }
                val highCount = studentStats.count { it.percentage != null && it.percentage!! >= 90f }
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ext.accent, modifier = Modifier.size(18.dp))
                        Text("Smart Insights", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("• $perfectCount student(s) currently hold 100% attendance", style = MaterialTheme.typography.bodySmall, color = StatusPresent)
                    Text("• $highCount student(s) are at 90% or above", style = MaterialTheme.typography.bodySmall, color = ext.textPrimary)
                    Text(
                        "• ${lowAttendance.size} student(s) are below the ${state.preferences.lowAttendanceThreshold}% target",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (lowAttendance.isEmpty()) StatusPresent else StatusLeave
                    )
                }
            }
        }

        // Quick Actions Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Quick Actions", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickActionTile("Mark Attendance", Icons.Rounded.HowToReg, StatusPresent, Modifier.weight(1f)) {
                        onNavigateTab(AppDestination.MARK)
                    }
                    QuickActionTile("Students List", Icons.Rounded.People, ext.accent, Modifier.weight(1f)) {
                        onOpenSecondary(SecondaryRoute.STUDENTS)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickActionTile("Faculty Directory", Icons.Rounded.School, StatusOnDuty, Modifier.weight(1f)) {
                        onOpenSecondary(SecondaryRoute.FACULTY)
                    }
                    QuickActionTile("Export Center", Icons.Rounded.BarChart, StatusLeave, Modifier.weight(1f)) {
                        onOpenSecondary(SecondaryRoute.EXPORT)
                    }
                }
            }
        }

        // Upcoming Holiday Widget
        if (upcomingHoliday != null) {
            item {
                GlassCard(onClick = { onOpenSecondary(SecondaryRoute.HOLIDAYS) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = StatusHoliday, modifier = Modifier.size(20.dp))
                            Text("Holiday Calendar", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                        }
                        StatusPill(text = upcomingHoliday.type.label, color = StatusHoliday)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(upcomingHoliday.name, style = MaterialTheme.typography.titleLarge, color = ext.textPrimary)
                    Text("${upcomingHoliday.dateIso} • Tap to view all ${state.holidays.size} holidays", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                }
            }
        }

        // Low Attendance Alerts
        if (lowAttendance.isNotEmpty()) {
            item {
                GlassCard(borderColor = StatusLeave.copy(alpha = 0.45f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StatusLeave, modifier = Modifier.size(20.dp))
                            Text("Low Attendance Alert", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                        }
                        StatusPill(text = "${lowAttendance.size} below ${state.preferences.lowAttendanceThreshold}%", color = StatusLeave)
                    }
                    Spacer(Modifier.height(10.dp))
                    lowAttendance.take(4).forEach { stat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stat.student.name, style = MaterialTheme.typography.titleSmall, color = ext.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${stat.student.rollNumber} • Needs ${stat.classesNeededFor(state.preferences.lowAttendanceThreshold)} class(es)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.textSecondary
                                )
                            }
                            Text(
                                text = "%.0f%%".format(stat.percentage ?: 0f),
                                style = MonoNumericStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                                color = StatusAbsent
                            )
                        }
                    }
                }
            }
        }

        // Recent Activity
        item {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.History, contentDescription = null, tint = ext.accent, modifier = Modifier.size(18.dp))
                    Text("Recent Activity", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                }
                Spacer(Modifier.height(8.dp))
                if (state.activities.isEmpty()) {
                    Text("No activity logged yet. Mark attendance or add students to begin.", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                } else {
                    state.activities.take(4).forEach { entry ->
                        Column(modifier = Modifier.padding(vertical = 5.dp)) {
                            Text(entry.title, style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                            Text(entry.subtitle, style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                        }
                    }
                }
            }
        }
    }

    // Current Class Details Bottom Sheet
    selectedPeriodForSheet?.let { period ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val matchedFaculty = remember(state.faculty, period.facultyName) {
            state.faculty.firstOrNull {
                period.facultyName.isNotBlank() && it.name.equals(period.facultyName.trim(), ignoreCase = true)
            }
        }
        val activeNow = period.isActiveNow(nowTime)
        ModalBottomSheet(
            onDismissRequest = { selectedPeriodForSheet = null },
            sheetState = sheetState,
            containerColor = ext.glassSurfaceElevated
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        text = if (activeNow) "${period.label} • In Progress" else period.label,
                        color = if (activeNow) StatusPresent else ext.accent,
                        leadingDot = activeNow
                    )
                    Text(
                        text = "${period.startTimeFormatted} – ${period.endTimeFormatted}",
                        style = MonoNumericStyle.copy(fontSize = 12.sp),
                        color = ext.textSecondary
                    )
                }
                Text(period.subject, style = MaterialTheme.typography.headlineMedium, color = ext.textPrimary)
                Text(
                    buildString {
                        if (period.code.isNotBlank()) append("${period.code} • ")
                        append(period.facultyName.ifBlank { "Faculty unassigned" })
                        if (period.room.isNotBlank()) append(" • ${period.room}")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.textSecondary
                )
                if (activeNow) {
                    ProgressBarTrack(progress = period.progress(nowTime), color = StatusPresent)
                    Text("${period.remainingMinutes(nowTime)} minutes remaining", style = MaterialTheme.typography.labelSmall, color = StatusPresent)
                }

                val phone = matchedFaculty?.phone?.trim().orEmpty()
                if (phone.isNotBlank()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
                                runCatching { context.startActivity(intent) }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Call")
                        }
                        OutlinedButton(
                            onClick = {
                                val digits = phone.filter { it.isDigit() }
                                val waIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits"))
                                val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$phone"))
                                runCatching { context.startActivity(waIntent) }
                                    .onFailure { runCatching { context.startActivity(smsIntent) } }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Message")
                        }
                    }
                } else if (period.facultyName.isNotBlank()) {
                    Text(
                        "Add a phone number for ${period.facultyName} in Faculty Directory to enable quick Call/Message actions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary
                    )
                }

                PrimaryPillButton(
                    text = "Mark Period Attendance",
                    icon = Icons.Rounded.HowToReg,
                    onClick = {
                        selectedPeriodForSheet = null
                        onMarkPeriod(period.id)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sheet_mark_period_button")
                )
            }
        }
    }

    // Local-Only Storage & Connectivity Status Dialog
    if (showStorageStatus) {
        val lastBackup = formatBackupTimestamp(state.preferences.lastBackupAtMs)
        AlertDialog(
            onDismissRequest = { showStorageStatus = false },
            icon = { Icon(Icons.Rounded.Storage, contentDescription = null, tint = StatusPresent) },
            title = { Text("Storage & Connectivity") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = StatusLeave, modifier = Modifier.size(16.dp))
                        Text("Local-Only Mode (No Cloud Sync)", style = MaterialTheme.typography.titleSmall)
                    }
                    Text(
                        "All records are stored locally in app-private storage (attendx_nova_v2.xml). No backend server or cloud account is connected in this release.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    HorizontalDivider()
                    Text("• Students: ${state.students.size}", style = MaterialTheme.typography.bodySmall)
                    Text("• Faculty: ${state.faculty.size}", style = MaterialTheme.typography.bodySmall)
                    Text("• Timetable slots: ${state.periods.size}", style = MaterialTheme.typography.bodySmall)
                    Text("• Holidays: ${state.holidays.size}", style = MaterialTheme.typography.bodySmall)
                    Text("• Attendance sessions: ${state.sessions.size}", style = MaterialTheme.typography.bodySmall)
                    Text("• Last JSON backup: $lastBackup", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = { showStorageStatus = false }) { Text("Close") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showStorageStatus = false
                        onNavigateTab(AppDestination.SETTINGS)
                    }
                ) { Text("Backups") }
            }
        )
    }

    if (showEditProfile) {
        EditProfileDialog(
            profile = state.profile,
            onDismiss = { showEditProfile = false },
            onSave = {
                onUpdateProfile(it)
                showEditProfile = false
            }
        )
    }

    if (showNotifications) {
        AlertDialog(
            onDismissRequest = { showNotifications = false },
            title = { Text("Notifications") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (lowAttendance.isEmpty() && todayHoliday == null) {
                        Text("All caught up. No low-attendance alerts or campus notices right now.")
                    } else {
                        todayHoliday?.let {
                            Text("Holiday Today: ${it.name} (${it.type.label})")
                        }
                        if (lowAttendance.isNotEmpty()) {
                            Text("${lowAttendance.size} student(s) are below the ${state.preferences.lowAttendanceThreshold}% threshold:")
                            lowAttendance.take(5).forEach {
                                Text("• ${it.student.name} — %.0f%%".format(it.percentage ?: 0f), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNotifications = false }) { Text("Close") }
            }
        )
    }
}

private fun formatBackupTimestamp(timestampMs: Long): String {
    if (timestampMs <= 0L) return "Never"
    val date = Instant.ofEpochMilli(timestampMs).atZone(ZoneId.systemDefault()).toLocalDate()
    return date.format(DateTimeFormatter.ofPattern("MMM dd, yyyy"))
}

@Composable
private fun SecurityCheckRow(label: String, badge: String, color: Color) {
    val ext = LocalAttendXColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                if (badge == "Deferred") Icons.Rounded.Lock else Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(15.dp)
            )
            Text(label, style = MaterialTheme.typography.bodySmall, color = ext.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Text(badge, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

@Composable
private fun LegendRow(label: String, count: Int, color: Color) {
    val ext = LocalAttendXColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
            Text(label, style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
        }
        Text(count.toString(), style = MonoNumericStyle.copy(fontSize = 13.sp), color = ext.textPrimary)
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val ext = LocalAttendXColors.current
    GlassCard(
        modifier = modifier,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(14.dp),
        onClick = onClick
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = ext.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun EditProfileDialog(
    profile: ClassProfile,
    onDismiss: () -> Unit,
    onSave: (ClassProfile) -> Unit
) {
    var name by remember { mutableStateOf(profile.repName) }
    var email by remember { mutableStateOf(profile.repEmail) }
    var roll by remember { mutableStateOf(profile.repRoll) }
    var institution by remember { mutableStateOf(profile.institution) }
    var department by remember { mutableStateOf(profile.department) }
    var section by remember { mutableStateOf(profile.section) }
    var semester by remember { mutableStateOf(profile.semester) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Class Profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Rep Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = roll, onValueChange = { roll = it }, label = { Text("Roll Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = institution, onValueChange = { institution = it }, label = { Text("Institution") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = department, onValueChange = { department = it }, label = { Text("Department") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = semester, onValueChange = { semester = it }, label = { Text("Semester") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = section, onValueChange = { section = it }, label = { Text("Section") }, singleLine = true, modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    profile.copy(
                        repName = name.trim().ifBlank { "Class Representative" },
                        repRoll = roll.trim(),
                        repEmail = email.trim(),
                        institution = institution.trim(),
                        department = department.trim(),
                        semester = semester.trim(),
                        section = section.trim()
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
