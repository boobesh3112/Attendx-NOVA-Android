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
import androidx.compose.material.icons.rounded.Coffee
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
import androidx.compose.runtime.DisposableEffect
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.attendx.nova.R
import com.attendx.nova.data.AttendanceAnalytics
import com.attendx.nova.data.BackupReminderFrequency
import com.attendx.nova.data.DashboardMetrics
import com.attendx.nova.data.NetworkStatusState
import com.attendx.nova.data.ScheduleDayStatus
import com.attendx.nova.model.AppDestination
import com.attendx.nova.model.ClassProfile
import com.attendx.nova.model.Period
import com.attendx.nova.model.SecondaryRoute
import com.attendx.nova.ui.components.AttendanceDonutChart
import com.attendx.nova.ui.components.AttendXBanner
import com.attendx.nova.ui.components.AttendXModalDialog
import com.attendx.nova.ui.components.ClassesEndedCard
import com.attendx.nova.ui.components.ClassLoggingStreakCard
import com.attendx.nova.ui.components.FeedbackSeverity
import com.attendx.nova.ui.components.GlassCard
import com.attendx.nova.ui.components.LiveAttendanceCard
import com.attendx.nova.ui.components.LiveStatusCard
import com.attendx.nova.ui.components.MetricTile
import com.attendx.nova.ui.components.MonthlyAttendanceCard
import com.attendx.nova.ui.components.NetworkStatusBubble
import com.attendx.nova.ui.components.NetworkStatusDialog
import com.attendx.nova.ui.components.PrimaryPillButton
import com.attendx.nova.ui.components.ProfileAvatar
import com.attendx.nova.ui.components.ProgressBarTrack
import com.attendx.nova.ui.components.StatusPill
import com.attendx.nova.ui.components.TodayScheduleCard
import com.attendx.nova.ui.components.WeeklyAttendanceCard
import com.attendx.nova.ui.components.blurScrollReveal
import com.attendx.nova.ui.components.rememberRevealRegistry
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
    networkStatus: NetworkStatusState,
    onRecheckNetwork: () -> Unit,
    onNavigateTab: (AppDestination) -> Unit,
    onOpenSecondary: (SecondaryRoute) -> Unit,
    onUpdateProfile: (ClassProfile, Boolean) -> Unit,
    onLoadSampleClass: () -> Unit,
    onMarkPeriod: (String) -> Unit = { _ -> onNavigateTab(AppDestination.MARK) },
    bannerRevision: Int = 0,
    isBannerVisible: (String, Boolean, String) -> Boolean = { _, active, _ -> active },
    onDismissBanner: (String, String) -> Unit = { _, _ -> },
    contentPadding: PaddingValues
) {
    val ext = LocalAttendXColors.current
    val context = LocalContext.current
    val reveal = rememberRevealRegistry("home_dashboard")

    // Track local date and minute boundary here so current-class / Classes Ended state updates
    // promptly as time passes or the app resumes, without recomposing the dashboard every second.
    var today by remember { mutableStateOf(LocalDate.now()) }
    var nowTime by remember { mutableStateOf(LocalTime.now()) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val d = LocalDate.now()
                val t = LocalTime.now()
                if (d != today) today = d
                nowTime = t
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        while (true) {
            val current = LocalTime.now()
            val currentDate = LocalDate.now()
            if (currentDate != today) today = currentDate
            if (current.hour != nowTime.hour || current.minute != nowTime.minute) {
                nowTime = current
            }
            val millisUntilNextMinute = ((60 - current.second) * 1_000L - current.nano / 1_000_000L)
                .coerceIn(250L, 60_500L)
            delay(millisUntilNextMinute)
        }
    }

    val todayIso = today.toString()
    val greeting = when (nowTime.hour) {
        in 5..11 -> "Good Morning"
        in 12..16 -> "Good Afternoon"
        else -> "Good Evening"
    }

    val scheduleSnapshot = remember(state.periods, state.holidays, today, nowTime.hour, nowTime.minute) {
        DashboardMetrics.computeScheduleSnapshot(state.periods, state.holidays, today, nowTime)
    }
    val todayHoliday = scheduleSnapshot.holiday
    val upcomingHoliday = remember(state.holidays, today) {
        state.holidays
            .filter { (AttendanceAnalytics.parseDate(it.dateIso) ?: LocalDate.MIN) >= today }
            .minByOrNull { it.dateIso }
    }
    val currentPeriod = scheduleSnapshot.currentItem?.takeIf { !it.period.isBreak }?.period
    val activeBreak = scheduleSnapshot.currentItem?.takeIf { it.period.isBreak }?.period
    val nextPeriod = scheduleSnapshot.nextClassItem?.period
    val completedPeriods = scheduleSnapshot.completedClassCount
    val remainingPeriods = scheduleSnapshot.remainingClassCount

    val todaySession = state.sessions.firstOrNull { it.dateIso == todayIso && it.periodId == "daily" }
    val liveAttendance = remember(state.sessions, state.students, today) {
        DashboardMetrics.computeLiveAttendance(state.sessions, state.students, today)
    }
    val daySeries = remember(state.sessions) { AttendanceAnalytics.computeDaySeries(state.sessions) }
    val avg30Day = remember(daySeries, today) {
        val last30 = daySeries.filter { !it.date.isBefore(today.minusDays(29)) }
        AttendanceAnalytics.computeOverallPercentage(last30)
    }
    val weeklySummary = remember(state.sessions, today) {
        DashboardMetrics.computeWeeklySummary(state.sessions, today, useCalendarWeek = false)
    }
    val monthlySummary = remember(state.sessions, today) {
        DashboardMetrics.computeMonthlySummary(state.sessions, today)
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

    val streakDetails = remember(state.sessions, state.holidays, today) {
        DashboardMetrics.computeLoggingStreakDetails(state.sessions, state.holidays, today)
    }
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
    var showNetworkDialog by remember { mutableStateOf(false) }
    var selectedPeriodForSheet by remember { mutableStateOf<Period?>(null) }

    val monthFormatter = remember { DateTimeFormatter.ofPattern("MMM yy") }

    LazyColumn(
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        // Header Row
        item(key = "home_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .blurScrollReveal("home_header", 0, reveal),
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
                    NetworkStatusBubble(
                        status = networkStatus,
                        onClick = { showNetworkDialog = true }
                    )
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

        // Contextual status banners (offline, backup reminder due, missing tutor contact)
        item(key = "home_contextual_banners") {
            val backupFreq = remember(state.preferences.backupReminderFrequency) {
                BackupReminderFrequency.fromId(state.preferences.backupReminderFrequency)
            }
            val backupDue = remember(backupFreq, state.preferences.lastBackupAtMs, today) {
                backupFreq.isDue(state.preferences.lastBackupAtMs, System.currentTimeMillis())
            }
            val backupSig = "${backupFreq.id}:${state.preferences.lastBackupAtMs}"
            val showBackupBanner = remember(bannerRevision, backupDue, backupSig) {
                isBannerVisible("home_backup_due", backupDue, backupSig)
            }

            val missingTutor = state.profile.tutorName.isBlank() ||
                (state.profile.tutorPhone.isBlank() && state.profile.tutorEmail.isBlank())
            val tutorSig = "${state.profile.tutorName.isBlank()}:${state.profile.tutorPhone.isBlank()}:${state.profile.tutorEmail.isBlank()}"
            val showTutorBanner = remember(bannerRevision, missingTutor, tutorSig) {
                isBannerVisible("home_missing_tutor", missingTutor, tutorSig)
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AttendXBanner(
                    visible = !networkStatus.isOnline,
                    title = "You're offline",
                    message = "Local attendance records still work safely. Cloud sign-in and Nova assistant need a connection.",
                    severity = FeedbackSeverity.WARNING,
                    actionLabel = "Retry",
                    onAction = onRecheckNetwork,
                    testTag = "home_offline_banner"
                )
                AttendXBanner(
                    visible = showBackupBanner,
                    title = "Backup reminder due",
                    message = "Your ${backupFreq.label.lowercase()} JSON backup is due. Export a copy so attendance logs stay recoverable.",
                    severity = FeedbackSeverity.WARNING,
                    actionLabel = "Backup Now",
                    onAction = { onOpenSecondary(SecondaryRoute.SETTINGS_DATA_BACKUP) },
                    onDismiss = { onDismissBanner("home_backup_due", backupSig) },
                    testTag = "home_backup_due_banner"
                )
                AttendXBanner(
                    visible = showTutorBanner,
                    title = "Tutor contact incomplete",
                    message = "Add your class tutor's phone or email so one-tap report sharing works directly.",
                    severity = FeedbackSeverity.INFO,
                    actionLabel = "Add Details",
                    onAction = { showEditProfile = true },
                    onDismiss = { onDismissBanner("home_missing_tutor", tutorSig) },
                    testTag = "home_missing_tutor_banner"
                )
            }
        }

        // Greeting & Class Card
        item(key = "home_greeting") {
            GlassCard(modifier = Modifier.blurScrollReveal("home_greeting", 1, reveal)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ProfileAvatar(
                        photoPath = state.profile.photoPath,
                        initials = state.profile.initials,
                        size = 54.dp,
                        avatarVersion = state.avatarVersion
                    )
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

        // Live Status Card (isolated ticking clock — never recomposes full dashboard every second)
        item(key = "home_live_status") {
            LiveStatusCard(
                periods = state.periods,
                holidays = state.holidays,
                onDateChanged = { newDate ->
                    today = newDate
                    nowTime = LocalTime.now()
                },
                onClick = { showNetworkDialog = true },
                modifier = Modifier.blurScrollReveal("home_live_status", 2, reveal)
            )
        }

        // Optional onboarding nudge when empty
        if (state.students.isEmpty()) {
            item(key = "home_empty_roster") {
                GlassCard(
                    borderColor = ext.accent.copy(alpha = 0.55f),
                    modifier = Modifier.blurScrollReveal("home_empty_roster", 3, reveal)
                ) {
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

        // Current Class / Holiday / Classes Ended live-status area
        item(key = "home_current_class") {
            when (scheduleSnapshot.status) {
                ScheduleDayStatus.HOLIDAY -> {
                    val holiday = todayHoliday
                    if (holiday != null) {
                        GlassCard(
                            borderColor = StatusHoliday.copy(alpha = 0.55f),
                            onClick = { onOpenSecondary(SecondaryRoute.HOLIDAYS) },
                            modifier = Modifier
                                .blurScrollReveal("home_current_class", 3, reveal)
                                .testTag("dashboard_holiday_card")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(text = holiday.type.label, color = StatusHoliday, icon = Icons.Rounded.Celebration)
                                Text(holiday.dateIso, style = MonoNumericStyle.copy(fontSize = 12.sp), color = ext.textSecondary)
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(holiday.name, style = MaterialTheme.typography.headlineMedium, color = ext.textPrimary)
                            Text(
                                holiday.description.ifBlank { "Classes suspended today • Check calendar for schedule." },
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textSecondary
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("View Holiday Calendar", style = MaterialTheme.typography.labelLarge, color = ext.accent)
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = ext.accent, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
                ScheduleDayStatus.AFTER_CLASS -> {
                    ClassesEndedCard(
                        onClick = { onNavigateTab(AppDestination.SCHEDULE) }
                    )
                }
                ScheduleDayStatus.IN_CLASS -> {
                    val period = currentPeriod
                    if (period != null) {
                        GlassCard(
                            borderColor = StatusPresent.copy(alpha = 0.45f),
                            onClick = { selectedPeriodForSheet = period },
                            modifier = Modifier
                                .blurScrollReveal("home_current_class", 3, reveal)
                                .testTag("dashboard_current_class_card")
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
                                StatusPill(text = "In Progress • ${period.remainingMinutes(nowTime)}m left", color = StatusPresent, leadingDot = true)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "${period.label} • ${period.subject}",
                                style = MaterialTheme.typography.titleLarge,
                                color = ext.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${period.facultyName.ifBlank { "Faculty unassigned" }} • ${period.room.ifBlank { "Room TBD" }} • ${period.startTimeFormatted}–${period.endTimeFormatted}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textSecondary
                            )
                            Spacer(Modifier.height(10.dp))
                            ProgressBarTrack(progress = period.progress(nowTime), color = StatusPresent)
                            Spacer(Modifier.height(6.dp))
                            Text("Tap for class details, faculty contact & mark attendance", style = MaterialTheme.typography.labelSmall, color = ext.accent)
                        }
                    }
                }
                ScheduleDayStatus.BREAK -> {
                    val brk = activeBreak
                    GlassCard(
                        borderColor = StatusLeave.copy(alpha = 0.45f),
                        onClick = {
                            if (nextPeriod != null) selectedPeriodForSheet = nextPeriod
                            else onNavigateTab(AppDestination.SCHEDULE)
                        },
                        modifier = Modifier
                            .blurScrollReveal("home_current_class", 3, reveal)
                            .testTag("dashboard_break_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.Coffee, contentDescription = null, tint = StatusLeave, modifier = Modifier.size(16.dp))
                                Text("BREAK", style = MaterialTheme.typography.labelSmall, color = ext.textSecondary)
                            }
                            StatusPill(
                                text = "Break • ${brk?.remainingMinutes(nowTime) ?: 0}m left",
                                color = StatusLeave,
                                leadingDot = true
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            brk?.subject?.ifBlank { "Scheduled Break" } ?: "Scheduled Break",
                            style = MaterialTheme.typography.titleLarge,
                            color = ext.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (brk != null) {
                            Text(
                                "${brk.startTimeFormatted}–${brk.endTimeFormatted}${if (nextPeriod != null) " • Next: ${nextPeriod.label} ${nextPeriod.subject}" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textSecondary
                            )
                            Spacer(Modifier.height(10.dp))
                            ProgressBarTrack(progress = brk.progress(nowTime), color = StatusLeave)
                        }
                    }
                }
                ScheduleDayStatus.BEFORE_CLASS -> {
                    GlassCard(
                        borderColor = ext.glassBorder,
                        onClick = {
                            if (nextPeriod != null) selectedPeriodForSheet = nextPeriod
                            else onNavigateTab(AppDestination.SCHEDULE)
                        },
                        modifier = Modifier
                            .blurScrollReveal("home_current_class", 3, reveal)
                            .testTag("dashboard_current_class_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = ext.accent, modifier = Modifier.size(16.dp))
                                Text("UPCOMING CLASS", style = MaterialTheme.typography.labelSmall, color = ext.textSecondary)
                            }
                            StatusPill(text = "Before Classes", color = ext.accent)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            nextPeriod?.let { "Starts ${it.startTimeFormatted} • ${it.subject}" } ?: "Classes haven't started yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = ext.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "${scheduleSnapshot.totalClassCount} scheduled today${if (nextPeriod != null) " • Tap for details" else ""}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary
                        )
                    }
                }
                ScheduleDayStatus.BETWEEN_CLASSES -> {
                    GlassCard(
                        borderColor = ext.glassBorder,
                        onClick = {
                            if (nextPeriod != null) selectedPeriodForSheet = nextPeriod
                            else onNavigateTab(AppDestination.SCHEDULE)
                        },
                        modifier = Modifier
                            .blurScrollReveal("home_current_class", 3, reveal)
                            .testTag("dashboard_current_class_card")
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
                            StatusPill(text = "Between Classes", color = StatusOnDuty)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            nextPeriod?.let { "Next: ${it.label} • ${it.subject}" } ?: "Between scheduled classes",
                            style = MaterialTheme.typography.titleMedium,
                            color = ext.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "$completedPeriods finished • $remainingPeriods remaining${if (nextPeriod != null) " • Starts ${nextPeriod.startTimeFormatted}" else ""}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary
                        )
                    }
                }
                ScheduleDayStatus.NO_TIMETABLE -> {
                    GlassCard(
                        borderColor = ext.glassBorder,
                        onClick = { onNavigateTab(AppDestination.SCHEDULE) },
                        modifier = Modifier
                            .blurScrollReveal("home_current_class", 3, reveal)
                            .testTag("dashboard_no_schedule_card")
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
                            StatusPill(text = "No Schedule", color = ext.accent)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("No classes scheduled today", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                        Text("Tap to build your weekly timetable.", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                    }
                }
            }
        }

        // Primary Summary 2x2 Grid + 30-Day Avg Progress Bar
        item(key = "home_summary") {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.blurScrollReveal("home_summary", 4, reveal)
            ) {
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
                        onClick = { onOpenSecondary(SecondaryRoute.REPORTS) }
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

        // Live Attendance Card (aggregated across today's sessions)
        item(key = "home_live_attendance") {
            LiveAttendanceCard(
                summary = liveAttendance,
                thresholdPercent = state.preferences.lowAttendanceThreshold,
                onMarkClick = { onNavigateTab(AppDestination.MARK) },
                modifier = Modifier.blurScrollReveal("home_live_attendance", 5, reveal)
            )
        }

        // Weekly Attendance & Monthly Attendance Rich Cards
        item(key = "home_weekly_monthly") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.blurScrollReveal("home_weekly_monthly", 5, reveal)
            ) {
                WeeklyAttendanceCard(
                    summary = weeklySummary,
                    thresholdPercent = state.preferences.lowAttendanceThreshold,
                    onClick = { onOpenSecondary(SecondaryRoute.REPORTS) },
                    modifier = Modifier.weight(1f)
                )
                MonthlyAttendanceCard(
                    summary = monthlySummary,
                    thresholdPercent = state.preferences.lowAttendanceThreshold,
                    onClick = { onOpenSecondary(SecondaryRoute.REPORTS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Today's Schedule Card (includes breaks, faculty, holiday/empty states, Open Timetable CTA)
        item(key = "home_today_schedule") {
            TodayScheduleCard(
                snapshot = scheduleSnapshot,
                onPeriodClick = { selectedPeriodForSheet = it },
                onOpenTimetable = { onNavigateTab(AppDestination.SCHEDULE) },
                modifier = Modifier.blurScrollReveal("home_today_schedule", 5, reveal)
            )
        }

        // Class Logging Streak Card (current, best, recent 7 days, milestones)
        item(key = "home_streak") {
            ClassLoggingStreakCard(
                details = streakDetails,
                modifier = Modifier.blurScrollReveal("home_streak", 5, reveal)
            )
        }

        // Today's Distribution Donut
        item(key = "home_donut") {
            GlassCard(modifier = Modifier.blurScrollReveal("home_donut", 5, reveal)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    AttendanceDonutChart(
                        present = liveAttendance.attended - liveAttendance.onDuty,
                        absent = liveAttendance.absent,
                        onDuty = liveAttendance.onDuty,
                        leave = liveAttendance.leave,
                        size = 104.dp
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Today's Distribution", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                        LegendRow("Present", liveAttendance.attended - liveAttendance.onDuty, StatusPresent)
                        LegendRow("On Duty", liveAttendance.onDuty, StatusOnDuty)
                        LegendRow("Absent", liveAttendance.absent, StatusAbsent)
                        Text(
                            liveAttendance.sourceLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.textSecondary
                        )
                    }
                }
            }
        }

        // Monthly Timeline Card (real aggregated buckets)
        if (monthlyBuckets.isNotEmpty()) {
            item(key = "home_monthly_timeline") {
                GlassCard(modifier = Modifier.blurScrollReveal("home_monthly_timeline", 5, reveal)) {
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
        item(key = "home_day_progress") {
            GlassCard(modifier = Modifier.blurScrollReveal("home_day_progress", 5, reveal)) {
                val todayClasses = scheduleSnapshot.items.filter { !it.period.isBreak }.map { it.period }
                val startMin = todayClasses.minOfOrNull { it.startMinutes } ?: (8 * 60 + 40)
                val endMin = todayClasses.maxOfOrNull { it.endMinutes } ?: (16 * 60)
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
        item(key = "home_security_readiness") {
            val hasRecentBackup = state.preferences.lastBackupAtMs > 0L &&
                (System.currentTimeMillis() - state.preferences.lastBackupAtMs) < 14L * 86_400_000L
            val activeChecks = 1 + (if (hasRecentBackup) 1 else 0)
            val backupLabel = formatBackupTimestamp(state.preferences.lastBackupAtMs)
            GlassCard(
                onClick = { onNavigateTab(AppDestination.SETTINGS) },
                modifier = Modifier.blurScrollReveal("home_security_readiness", 5, reveal)
            ) {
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
            item(key = "home_smart_insights") {
                val perfectCount = studentStats.count { it.percentage != null && it.percentage!! >= 99.9f }
                val highCount = studentStats.count { it.percentage != null && it.percentage!! >= 90f }
                GlassCard(modifier = Modifier.blurScrollReveal("home_smart_insights", 5, reveal)) {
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
        item(key = "home_quick_actions") {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.blurScrollReveal("home_quick_actions", 5, reveal)
            ) {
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
            item(key = "home_upcoming_holiday") {
                GlassCard(
                    onClick = { onOpenSecondary(SecondaryRoute.HOLIDAYS) },
                    modifier = Modifier.blurScrollReveal("home_upcoming_holiday", 5, reveal)
                ) {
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
            item(key = "home_low_alerts") {
                GlassCard(
                    borderColor = StatusLeave.copy(alpha = 0.45f),
                    modifier = Modifier.blurScrollReveal("home_low_alerts", 5, reveal)
                ) {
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
        item(key = "home_recent_activity") {
            GlassCard(modifier = Modifier.blurScrollReveal("home_recent_activity", 5, reveal)) {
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
        val sheetNow = remember(period) { LocalTime.now() }
        val activeNow = todayHoliday == null && period.isActiveNow(sheetNow)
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
                    ProgressBarTrack(progress = period.progress(sheetNow), color = StatusPresent)
                    Text("${period.remainingMinutes(sheetNow)} minutes remaining", style = MaterialTheme.typography.labelSmall, color = StatusPresent)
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

    // Honest Network & Local Storage Status Dialog
    if (showNetworkDialog) {
        NetworkStatusDialog(
            status = networkStatus,
            studentsCount = state.students.size,
            sessionsCount = state.sessions.size,
            lastBackupMs = state.preferences.lastBackupAtMs,
            onRecheck = onRecheckNetwork,
            onOpenSettings = { onNavigateTab(AppDestination.SETTINGS) },
            onDismiss = { showNetworkDialog = false }
        )
    }

    if (showEditProfile) {
        EditProfileSheet(
            profile = state.profile,
            avatarVersion = state.avatarVersion,
            onDismiss = { showEditProfile = false },
            onSave = { updated, avatarChanged ->
                onUpdateProfile(updated, avatarChanged)
                showEditProfile = false
            }
        )
    }

    if (showNotifications) {
        AttendXModalDialog(
            title = "Notifications",
            severity = if (lowAttendance.isNotEmpty()) FeedbackSeverity.WARNING else FeedbackSeverity.INFO,
            onDismiss = { showNotifications = false },
            confirmLabel = "Close",
            onConfirm = { showNotifications = false },
            onDismissAction = null,
            testTag = "home_notifications_modal"
        ) {
            if (lowAttendance.isEmpty() && todayHoliday == null) {
                Text(
                    "All caught up. No low-attendance alerts or campus notices right now.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.textSecondary
                )
            } else {
                todayHoliday?.let {
                    Text(
                        "Holiday Today: ${it.name} (${it.type.label})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = StatusHoliday
                    )
                }
                if (lowAttendance.isNotEmpty()) {
                    Text(
                        "${lowAttendance.size} student(s) are below the ${state.preferences.lowAttendanceThreshold}% threshold:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.textPrimary
                    )
                    lowAttendance.take(5).forEach {
                        Text(
                            "• ${it.student.name} — %.0f%%".format(it.percentage ?: 0f),
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary
                        )
                    }
                }
            }
        }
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

