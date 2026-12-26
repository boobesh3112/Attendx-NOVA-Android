package com.attendx.nova.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.attendx.nova.R
import com.attendx.nova.data.ScheduleDayStatus

// ---------------------------------------------------------------------------
// 5. Today's Schedule Widget (with distinct Classes Ended state)
// ---------------------------------------------------------------------------
class TodayScheduleWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayScheduleWidget()
}

class TodayScheduleWidget : GlanceAppWidget() {
    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition
    override val sizeMode: SizeMode = SizeMode.Responsive(WidgetSizeTier.RESPONSIVE_BUCKETS)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val rc = loadWidgetRenderContext(context, id)
        val snap = rc.snapshot
        val palette = rc.palette
        val progressBar = WidgetChartBitmaps.renderProgressBar(
            context = context,
            progress = snap.currentPeriod?.progress ?: 0f,
            startColor = (if (snap.scheduleStatus == ScheduleDayStatus.BREAK) palette.amber else palette.green).toArgb(),
            endColor = palette.cyan.toArgb(),
            trackColor = palette.trackArgb,
            widthDp = 220f,
            heightDp = 6f
        )
        val endedBadge = WidgetChartBitmaps.renderClassesEndedBadge(context, palette.green.toArgb(), 52f)

        provideContent {
            val _rev = currentState<Preferences>()[WidgetScheduler.KEY_WIDGET_REVISION] ?: 0
            val tier = WidgetSizeTier.classify(LocalSize.current.width.value, LocalSize.current.height.value)

            WidgetShell(
                context = context,
                palette = palette,
                route = WidgetDeepLinkRoute.SCHEDULE,
                periodId = snap.currentPeriod?.id ?: snap.nextClass?.id.orEmpty(),
                paddingDp = if (tier == WidgetSizeTier.SMALL_1X1) 8.dp else 12.dp
            ) {
                if (rc.isLockedMasked) {
                    WidgetLockedPlaceholder("Today's Schedule", tier, palette)
                } else {
                    TodayScheduleWidgetContent(context, tier, snap, rc.settings, palette, progressBar, endedBadge)
                }
            }
        }
    }

    override fun onCompositionError(context: Context, glanceId: GlanceId, appWidgetId: Int, throwable: Throwable) {
        fallbackCompositionErrorViews(context, appWidgetId, "Today's Schedule")
    }
}

@Composable
private fun TodayScheduleWidgetContent(
    context: Context,
    tier: WidgetSizeTier,
    snap: WidgetDataSnapshot,
    settings: WidgetGlobalSettings,
    palette: WidgetPalette,
    progressBar: Bitmap,
    endedBadge: Bitmap
) {
    if (snap.scheduleStatus == ScheduleDayStatus.AFTER_CLASS) {
        Column(
            modifier = GlanceModifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                provider = ImageProvider(endedBadge),
                contentDescription = "All scheduled classes for today have ended",
                modifier = GlanceModifier.size(if (tier == WidgetSizeTier.SMALL_1X1) 30.dp else 44.dp)
            )
            if (tier != WidgetSizeTier.SMALL_1X1) {
                Spacer(GlanceModifier.height(6.dp))
                Text(
                    text = "Classes Ended",
                    style = TextStyle(color = ColorProvider(palette.textPrimary), fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                    maxLines = 1
                )
                Text(
                    text = "All classes completed for today",
                    style = TextStyle(color = ColorProvider(palette.textSecondary), fontSize = 10.sp, textAlign = TextAlign.Center),
                    maxLines = 1
                )
            }
        }
        return
    }

    if (tier == WidgetSizeTier.SMALL_1X1) {
        Column(modifier = GlanceModifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_schedule),
                contentDescription = snap.classStatusShortLabel,
                colorFilter = ColorFilter.tint(ColorProvider(palette.accent)),
                modifier = GlanceModifier.size(20.dp)
            )
            Text(
                text = if (snap.totalClassCount == 0) "—" else "${snap.completedClassCount}/${snap.totalClassCount}",
                style = TextStyle(color = ColorProvider(palette.textPrimary), fontSize = 11.sp, fontWeight = FontWeight.Bold),
                maxLines = 1
            )
        }
        return
    }

    val statusColor = when (snap.scheduleStatus) {
        ScheduleDayStatus.IN_CLASS -> palette.green
        ScheduleDayStatus.BREAK -> palette.amber
        ScheduleDayStatus.HOLIDAY -> palette.holiday
        ScheduleDayStatus.BETWEEN_CLASSES -> palette.cyan
        else -> palette.accent
    }

    val cur = snap.currentPeriod
    val next = snap.nextClass

    Column(modifier = GlanceModifier.fillMaxSize()) {
        WidgetHeaderRow(context, "Today's Schedule", WidgetKind.TODAY_SCHEDULE, palette, trailingText = if (snap.totalClassCount > 0) "${snap.completedClassCount}/${snap.totalClassCount}" else null)
        Spacer(GlanceModifier.height(4.dp))
        when (snap.scheduleStatus) {
            ScheduleDayStatus.HOLIDAY -> {
                WidgetStatusChip("Holiday", palette.holiday, palette)
                Spacer(GlanceModifier.height(6.dp))
                Text(snap.holidayName.ifBlank { "Holiday Today" }, style = TextStyle(color = ColorProvider(palette.textPrimary), fontSize = 13.sp, fontWeight = FontWeight.Bold), maxLines = 2)
                Text("Regular classes are suspended today", style = TextStyle(color = ColorProvider(palette.textSecondary), fontSize = 10.sp), maxLines = 2)
            }
            ScheduleDayStatus.NO_TIMETABLE -> {
                WidgetStatusChip("No Classes", palette.accent, palette)
                Spacer(GlanceModifier.height(6.dp))
                Text("No classes scheduled today", style = TextStyle(color = ColorProvider(palette.textPrimary), fontSize = 12.sp, fontWeight = FontWeight.Bold), maxLines = 2)
                Text("Tap to build your timetable", style = TextStyle(color = ColorProvider(palette.textSecondary), fontSize = 10.sp), maxLines = 1)
            }
            else -> {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = GlanceModifier.fillMaxWidth()) {
                    WidgetStatusChip(
                        if (cur != null) "${snap.classStatusShortLabel} • ${cur.remainingMinutes}m left" else snap.classStatusShortLabel,
                        statusColor,
                        palette
                    )
                    if (cur != null && tier != WidgetSizeTier.MEDIUM_2X2) {
                        Spacer(GlanceModifier.width(8.dp))
                        Text("${cur.startTimeFormatted}–${cur.endTimeFormatted}", style = TextStyle(color = ColorProvider(palette.textSecondary), fontSize = 9.sp), maxLines = 1)
                    }
                }
                Spacer(GlanceModifier.height(4.dp))
                val mainTitle = when {
                    !settings.showClassDetails -> "${snap.completedClassCount} of ${snap.totalClassCount} periods completed"
                    cur != null -> "${cur.label} • ${cur.subject}"
                    next != null -> "Next: ${next.label} • ${next.subject}"
                    else -> "Schedule updated"
                }
                Text(mainTitle, style = TextStyle(color = ColorProvider(palette.textPrimary), fontSize = 13.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                if (settings.showClassDetails && settings.showFacultyNames && (cur?.facultyName ?: next?.facultyName)?.isNotBlank() == true) {
                    Text(
                        text = cur?.facultyName?.ifBlank { next?.facultyName.orEmpty() } ?: next?.facultyName.orEmpty(),
                        style = TextStyle(color = ColorProvider(palette.textSecondary), fontSize = 9.sp),
                        maxLines = 1
                    )
                }
                if (cur != null) {
                    Spacer(GlanceModifier.height(4.dp))
                    Image(provider = ImageProvider(progressBar), contentDescription = "Current class progress", modifier = GlanceModifier.fillMaxWidth().height(5.dp))
                }
                if (tier != WidgetSizeTier.WIDE_4X1 && next != null && cur != null && settings.showClassDetails) {
                    Spacer(GlanceModifier.height(5.dp))
                    Text(
                        text = "Next: ${next.subject} (${next.startTimeFormatted})",
                        style = TextStyle(color = ColorProvider(palette.textSecondary), fontSize = 10.sp),
                        maxLines = 1
                    )
                }
                if (tier == WidgetSizeTier.XLARGE_4X4 && settings.showClassDetails) {
                    Spacer(GlanceModifier.height(6.dp))
                    snap.todayPeriods.take(5).forEach { p ->
                        Row(modifier = GlanceModifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(p.label, style = TextStyle(color = ColorProvider(if (p.isActive) palette.green else palette.accent), fontSize = 10.sp, fontWeight = FontWeight.Bold), modifier = GlanceModifier.width(30.dp))
                            Text(p.subject, style = TextStyle(color = ColorProvider(if (p.isCompleted) palette.textSecondary else palette.textPrimary), fontSize = 10.sp), maxLines = 1, modifier = GlanceModifier.defaultWeight())
                            Text(p.startTimeFormatted, style = TextStyle(color = ColorProvider(palette.textSecondary), fontSize = 9.sp))
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 6. Attendance Streak Widget
// ---------------------------------------------------------------------------
class StreakWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StreakWidget()
}

class StreakWidget : GlanceAppWidget() {
    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition
    override val sizeMode: SizeMode = SizeMode.Responsive(WidgetSizeTier.RESPONSIVE_BUCKETS)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val rc = loadWidgetRenderContext(context, id)
        val snap = rc.snapshot
        val palette = rc.palette
        val progressBar = WidgetChartBitmaps.renderProgressBar(
            context = context,
            progress = snap.milestoneProgress,
            startColor = palette.amber.toArgb(),
            endColor = palette.pink.toArgb(),
            trackColor = palette.trackArgb,
            widthDp = 210f,
            heightDp = 6f
        )

        provideContent {
            val _rev = currentState<Preferences>()[WidgetScheduler.KEY_WIDGET_REVISION] ?: 0
            val tier = WidgetSizeTier.classify(LocalSize.current.width.value, LocalSize.current.height.value)

            WidgetShell(context, palette, WidgetDeepLinkRoute.HOME, paddingDp = if (tier == WidgetSizeTier.SMALL_1X1) 6.dp else 12.dp) {
                if (rc.isLockedMasked) {
                    WidgetLockedPlaceholder("Streak", tier, palette)
                } else if (tier == WidgetSizeTier.SMALL_1X1) {
                    Column(modifier = GlanceModifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_widget_flame),
                            contentDescription = "Streak ${snap.currentStreak} days",
                            colorFilter = ColorFilter.tint(ColorProvider(if (snap.currentStreak > 0) palette.amber else palette.textSecondary)),
                            modifier = GlanceModifier.size(20.dp)
                        )
                        Text("${snap.currentStreak}d", style = TextStyle(color = ColorProvider(palette.textPrimary), fontSize = 13.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                    }
                } else {
                    Column(modifier = GlanceModifier.fillMaxSize()) {
                        WidgetHeaderRow(context, "Logging Streak", WidgetKind.STREAK, palette, trailingText = "Best ${snap.bestStreak}d")
                        Spacer(GlanceModifier.defaultWeight())
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                provider = ImageProvider(R.drawable.ic_widget_flame),
                                contentDescription = "Streak",
                                colorFilter = ColorFilter.tint(ColorProvider(if (snap.currentStreak > 0) palette.amber else palette.textSecondary)),
                                modifier = GlanceModifier.size(if (tier == WidgetSizeTier.WIDE_4X1) 24.dp else 30.dp)
                            )
                            Spacer(GlanceModifier.width(8.dp))
                            Column(modifier = GlanceModifier.defaultWeight()) {
                                Text(
                                    text = "${snap.currentStreak} ${if (snap.currentStreak == 1) "day" else "days"}",
                                    style = TextStyle(color = ColorProvider(palette.amber), fontSize = if (tier == WidgetSizeTier.WIDE_4X1) 16.sp else 20.sp, fontWeight = FontWeight.Bold),
                                    maxLines = 1
                                )
                                Text(snap.motivationalMessage, style = TextStyle(color = ColorProvider(palette.textSecondary), fontSize = 9.sp), maxLines = 1)
                            }
                        }
                        Spacer(GlanceModifier.defaultWeight())
                        if (tier != WidgetSizeTier.WIDE_4X1) {
                            Column {
                                Image(provider = ImageProvider(progressBar), contentDescription = "Next milestone ${snap.nextMilestone} days", modifier = GlanceModifier.fillMaxWidth().height(6.dp))
                                Spacer(GlanceModifier.height(6.dp))
                                Row(modifier = GlanceModifier.fillMaxWidth(), horizontalAlignment = Alignment.Horizontal.CenterHorizontally) {
                                    snap.streakDots.forEach { d ->
                                        val dotColor = when {
                                            d.isLogged -> palette.green
                                            d.isHoliday || d.isSunday -> palette.holiday
                                            else -> palette.textSecondary
                                        }
                                        Column(modifier = GlanceModifier.defaultWeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = when {
                                                    d.isLogged -> "●"
                                                    d.isHoliday -> "H"
                                                    d.isSunday -> "S"
                                                    else -> "○"
                                                },
                                                style = TextStyle(color = ColorProvider(dotColor), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            )
                                            Text(d.label, style = TextStyle(color = ColorProvider(if (d.isToday) palette.accent else palette.textSecondary), fontSize = 8.sp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onCompositionError(context: Context, glanceId: GlanceId, appWidgetId: Int, throwable: Throwable) {
        fallbackCompositionErrorViews(context, appWidgetId, "Attendance Streak")
    }
}

// ---------------------------------------------------------------------------
// 7. Next Class Countdown Widget
// ---------------------------------------------------------------------------
class NextClassCountdownWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NextClassCountdownWidget()
}

class NextClassCountdownWidget : GlanceAppWidget() {
    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition
    override val sizeMode: SizeMode = SizeMode.Responsive(WidgetSizeTier.RESPONSIVE_BUCKETS)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val rc = loadWidgetRenderContext(context, id)
        val snap = rc.snapshot
        val palette = rc.palette
        val endedBadge = WidgetChartBitmaps.renderClassesEndedBadge(context, palette.green.toArgb(), 44f)

        provideContent {
            val _rev = currentState<Preferences>()[WidgetScheduler.KEY_WIDGET_REVISION] ?: 0
            val tier = WidgetSizeTier.classify(LocalSize.current.width.value, LocalSize.current.height.value)
            val next = snap.nextClass
            val countdown = when (snap.scheduleStatus) {
                ScheduleDayStatus.HOLIDAY -> "Holiday"
                ScheduleDayStatus.NO_TIMETABLE -> "No Classes"
                ScheduleDayStatus.AFTER_CLASS -> "Ended"
                ScheduleDayStatus.IN_CLASS -> snap.currentPeriod?.let { "${WidgetSnapshotBuilder.formatDurationMinutes(it.remainingMinutes)} left" } ?: "Live"
                ScheduleDayStatus.BREAK -> snap.currentPeriod?.let { "Break ${WidgetSnapshotBuilder.formatDurationMinutes(it.remainingMinutes)}" } ?: "Break"
                else -> snap.minutesUntilNextClass?.let { "in ${WidgetSnapshotBuilder.formatDurationMinutes(it)}" } ?: "—"
            }
            val accent = when (snap.scheduleStatus) {
                ScheduleDayStatus.HOLIDAY -> palette.holiday
                ScheduleDayStatus.AFTER_CLASS -> palette.green
                ScheduleDayStatus.IN_CLASS -> palette.green
                ScheduleDayStatus.BREAK -> palette.amber
                else -> palette.cyan
            }

            WidgetShell(
                context = context,
                palette = palette,
                route = WidgetDeepLinkRoute.SCHEDULE,
                periodId = next?.id ?: snap.currentPeriod?.id.orEmpty(),
                paddingDp = if (tier == WidgetSizeTier.SMALL_1X1) 6.dp else 12.dp
            ) {
                if (rc.isLockedMasked) {
                    WidgetLockedPlaceholder("Next Class", tier, palette)
                } else if (tier == WidgetSizeTier.SMALL_1X1) {
                    Column(modifier = GlanceModifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
                        if (snap.scheduleStatus == ScheduleDayStatus.AFTER_CLASS) {
                            Image(provider = ImageProvider(endedBadge), contentDescription = "Classes Ended", modifier = GlanceModifier.size(28.dp))
                        } else {
                            Image(provider = ImageProvider(R.drawable.ic_widget_clock), contentDescription = countdown, colorFilter = ColorFilter.tint(ColorProvider(accent)), modifier = GlanceModifier.size(18.dp))
                            Text(countdown, style = TextStyle(color = ColorProvider(palette.textPrimary), fontSize = 10.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                        }
                    }
                } else if (tier == WidgetSizeTier.WIDE_4X1) {
                    Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            provider = ImageProvider(if (snap.scheduleStatus == ScheduleDayStatus.AFTER_CLASS) R.drawable.ic_widget_check else R.drawable.ic_widget_clock),
                            contentDescription = countdown,
                            colorFilter = if (snap.scheduleStatus == ScheduleDayStatus.AFTER_CLASS) null else ColorFilter.tint(ColorProvider(accent)),
                            modifier = GlanceModifier.size(24.dp)
                        )
                        Spacer(GlanceModifier.width(10.dp))
                        Column(modifier = GlanceModifier.defaultWeight()) {
                            Text(
                                text = when {
                                    snap.scheduleStatus == ScheduleDayStatus.AFTER_CLASS -> "Classes Ended"
                                    snap.scheduleStatus == ScheduleDayStatus.HOLIDAY -> snap.holidayName.ifBlank { "Holiday Today" }
                                    snap.scheduleStatus == ScheduleDayStatus.NO_TIMETABLE -> "No classes scheduled"
                                    !rc.settings.showClassDetails -> snap.classStatusShortLabel
                                    next != null -> "${next.label} • ${next.subject}"
                                    else -> snap.currentPeriod?.subject ?: "Schedule"
                                },
                                style = TextStyle(color = ColorProvider(palette.textPrimary), fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                            Text(
                                text = when {
                                    snap.scheduleStatus == ScheduleDayStatus.AFTER_CLASS -> "All classes completed for today"
                                    next != null && rc.settings.showClassDetails -> buildString {
                                        append("Starts ${next.startTimeFormatted}")
                                        if (rc.settings.showFacultyNames && next.facultyName.isNotBlank()) append(" • ${next.facultyName}")
                                    }
                                    else -> snap.dateLabel
                                },
                                style = TextStyle(color = ColorProvider(palette.textSecondary), fontSize = 9.sp),
                                maxLines = 1
                            )
                        }
                        WidgetStatusChip(countdown, accent, palette)
                    }
                } else {
                    Column(modifier = GlanceModifier.fillMaxSize()) {
                        WidgetHeaderRow(context, "Next Class", WidgetKind.NEXT_CLASS, palette)
                        Spacer(GlanceModifier.defaultWeight())
                        if (snap.scheduleStatus == ScheduleDayStatus.AFTER_CLASS) {
                            Column(modifier = GlanceModifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Image(provider = ImageProvider(endedBadge), contentDescription = "Classes Ended", modifier = GlanceModifier.size(40.dp))
                                Spacer(GlanceModifier.height(4.dp))
                                Text("Classes Ended", style = TextStyle(color = ColorProvider(palette.textPrimary), fontSize = 13.sp, fontWeight = FontWeight.Bold))
                                Text("All classes completed for today", style = TextStyle(color = ColorProvider(palette.textSecondary), fontSize = 9.sp), maxLines = 1)
                            }
                        } else {
                            Column {
                                Text(countdown, style = TextStyle(color = ColorProvider(accent), fontSize = 22.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                                Spacer(GlanceModifier.height(4.dp))
                                Text(
                                    text = when {
                                        snap.scheduleStatus == ScheduleDayStatus.HOLIDAY -> snap.holidayName.ifBlank { "Holiday Today" }
                                        snap.scheduleStatus == ScheduleDayStatus.NO_TIMETABLE -> "No classes scheduled"
                                        !rc.settings.showClassDetails -> snap.classStatusShortLabel
                                        next != null -> "${next.label} • ${next.subject}"
                                        else -> snap.currentPeriod?.subject ?: "No more classes"
                                    },
                                    style = TextStyle(color = ColorProvider(palette.textPrimary), fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                    maxLines = 2
                                )
                                if (next != null && rc.settings.showClassDetails) {
                                    Text(
                                        text = buildString {
                                            append("${next.startTimeFormatted}–${next.endTimeFormatted}")
                                            if (rc.settings.showFacultyNames && next.facultyName.isNotBlank()) append(" • ${next.facultyName}")
                                        },
                                        style = TextStyle(color = ColorProvider(palette.textSecondary), fontSize = 9.sp),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        Spacer(GlanceModifier.defaultWeight())
                        Spacer(GlanceModifier.height(2.dp))
                    }
                }
            }
        }
    }

    override fun onCompositionError(context: Context, glanceId: GlanceId, appWidgetId: Int, throwable: Throwable) {
        fallbackCompositionErrorViews(context, appWidgetId, "Next Class Countdown")
    }
}

// ---------------------------------------------------------------------------
// 8. AttendX Dashboard Widget (combined attendance, schedule, chart & actions)
// ---------------------------------------------------------------------------
class DashboardWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DashboardWidget()
}

class DashboardWidget : GlanceAppWidget() {
    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition
    override val sizeMode: SizeMode = SizeMode.Responsive(WidgetSizeTier.RESPONSIVE_BUCKETS)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val rc = loadWidgetRenderContext(context, id)
        val snap = rc.snapshot
        val palette = rc.palette
        val ringBitmap = WidgetChartBitmaps.renderAttendanceRing(
            context = context,
            percentage = if (rc.settings.showPercentages && !rc.isLockedMasked) snap.livePercentage else null,
            threshold = snap.lowAttendanceThreshold,
            palette = palette,
            sizeDp = 76f,
            showCenterText = rc.settings.showPercentages && !rc.isLockedMasked,
            centerLabelOverride = if (!rc.settings.showPercentages) "••%" else null
        )
        val weeklyChart = WidgetChartBitmaps.renderWeeklyBarChart(
            context = context,
            days = snap.weeklyDays,
            threshold = snap.lowAttendanceThreshold,
            palette = palette,
            widthDp = 230f,
            heightDp = 78f
        )

        provideContent {
            val _rev = currentState<Preferences>()[WidgetScheduler.KEY_WIDGET_REVISION] ?: 0
            val tier = WidgetSizeTier.classify(LocalSize.current.width.value, LocalSize.current.height.value)

            WidgetShell(context, palette, WidgetDeepLinkRoute.HOME, paddingDp = if (tier == WidgetSizeTier.SMALL_1X1) 6.dp else 12.dp) {
                if (rc.isLockedMasked) {
                    WidgetLockedPlaceholder("AttendX Nova", tier, palette)
                } else if (tier == WidgetSizeTier.SMALL_1X1) {
                    Box(modifier = GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Image(provider = ImageProvider(ringBitmap), contentDescription = "AttendX Dashboard", modifier = GlanceModifier.size(46.dp))
                    }
                } else {
                    Column(modifier = GlanceModifier.fillMaxSize()) {
                        WidgetHeaderRow(
                            context = context,
                            title = "AttendX Nova",
                            kind = WidgetKind.DASHBOARD,
                            palette = palette,
                            trailingText = if (rc.settings.showLastUpdated) snap.updatedAtLabel else null
                        )
                        Spacer(GlanceModifier.height(6.dp))
                        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Image(provider = ImageProvider(ringBitmap), contentDescription = "Today's attendance", modifier = GlanceModifier.size(if (tier == WidgetSizeTier.WIDE_4X1) 42.dp else 64.dp))
                            Spacer(GlanceModifier.width(10.dp))
                            Column(modifier = GlanceModifier.defaultWeight()) {
                                val scheduleLine = when {
                                    snap.scheduleStatus == ScheduleDayStatus.AFTER_CLASS -> "Classes Ended"
                                    snap.scheduleStatus == ScheduleDayStatus.HOLIDAY -> snap.holidayName.ifBlank { "Holiday" }
                                    snap.scheduleStatus == ScheduleDayStatus.NO_TIMETABLE -> "No classes today"
                                    !rc.settings.showClassDetails -> snap.classStatusShortLabel
                                    snap.currentPeriod != null -> "${snap.currentPeriod.label} • ${snap.currentPeriod.subject}"
                                    snap.nextClass != null -> "Next: ${snap.nextClass.subject}"
                                    else -> snap.classStatusShortLabel
                                }
                                Text(scheduleLine, style = TextStyle(color = ColorProvider(palette.textPrimary), fontSize = 12.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                                Text(
                                    text = "${snap.livePresent}P • ${snap.liveAbsent}A • ${snap.currentStreak}d streak",
                                    style = TextStyle(color = ColorProvider(palette.textSecondary), fontSize = 10.sp),
                                    maxLines = 1
                                )
                            }
                        }
                        if (tier == WidgetSizeTier.XLARGE_4X4) {
                            Spacer(GlanceModifier.height(8.dp))
                            Image(provider = ImageProvider(weeklyChart), contentDescription = "Weekly attendance chart", modifier = GlanceModifier.fillMaxWidth().defaultWeight())
                        }
                        if (tier == WidgetSizeTier.LARGE_4X2 || tier == WidgetSizeTier.XLARGE_4X4) {
                            Spacer(GlanceModifier.height(8.dp))
                            Row(modifier = GlanceModifier.fillMaxWidth()) {
                                WidgetQuickActionChip(context, "Mark", R.drawable.ic_widget_mark, WidgetDeepLinkRoute.MARK, palette, periodId = snap.quickMarkTargetPeriodId, dateIso = snap.dateIso, tint = palette.green, modifier = GlanceModifier.defaultWeight())
                                Spacer(GlanceModifier.width(5.dp))
                                WidgetQuickActionChip(context, "Schedule", R.drawable.ic_widget_schedule, WidgetDeepLinkRoute.SCHEDULE, palette, tint = palette.accent, modifier = GlanceModifier.defaultWeight())
                                Spacer(GlanceModifier.width(5.dp))
                                WidgetQuickActionChip(context, "Weekly", R.drawable.ic_widget_reports, WidgetDeepLinkRoute.REPORTS_WEEKLY, palette, tint = palette.cyan, modifier = GlanceModifier.defaultWeight())
                                Spacer(GlanceModifier.width(5.dp))
                                WidgetQuickActionChip(context, "Monthly", R.drawable.ic_widget_clock, WidgetDeepLinkRoute.REPORTS_MONTHLY, palette, tint = palette.pink, modifier = GlanceModifier.defaultWeight())
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onCompositionError(context: Context, glanceId: GlanceId, appWidgetId: Int, throwable: Throwable) {
        fallbackCompositionErrorViews(context, appWidgetId, "AttendX Dashboard")
    }
}
