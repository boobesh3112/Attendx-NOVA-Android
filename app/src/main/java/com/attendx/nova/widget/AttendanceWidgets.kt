package com.attendx.nova.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.action.clickable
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
import androidx.datastore.preferences.core.Preferences
import com.attendx.nova.R

// ---------------------------------------------------------------------------
// 1. Live Attendance Widget
// ---------------------------------------------------------------------------
class LiveAttendanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LiveAttendanceWidget()
}

class LiveAttendanceWidget : GlanceAppWidget() {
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
            sizeDp = 86f,
            showCenterText = rc.settings.showPercentages && !rc.isLockedMasked,
            centerLabelOverride = if (!rc.settings.showPercentages) "••%" else null
        )

        provideContent {
            val _rev = currentState<Preferences>()[WidgetScheduler.KEY_WIDGET_REVISION] ?: 0
            val tier = WidgetSizeTier.classify(LocalSize.current.width.value, LocalSize.current.height.value)
            val statusLabel = WidgetSnapshotBuilder.resolveAttendanceStatusLabel(snap.livePercentage, snap.lowAttendanceThreshold)
            val statusColor = palette.statusColor(snap.livePercentage, snap.lowAttendanceThreshold)

            WidgetShell(context, palette, WidgetDeepLinkRoute.HOME, paddingDp = if (tier == WidgetSizeTier.SMALL_1X1) 6.dp else 12.dp) {
                if (rc.isLockedMasked) {
                    WidgetLockedPlaceholder("Live Attendance", tier, palette)
                } else {
                    LiveAttendanceContent(context, tier, snap, rc.settings, palette, ringBitmap, statusLabel, statusColor)
                }
            }
        }
    }

    override fun onCompositionError(context: Context, glanceId: GlanceId, appWidgetId: Int, throwable: Throwable) {
        fallbackCompositionErrorViews(context, appWidgetId, "Live Attendance")
    }
}

@Composable
private fun LiveAttendanceContent(
    context: Context,
    tier: WidgetSizeTier,
    snap: WidgetDataSnapshot,
    settings: WidgetGlobalSettings,
    palette: WidgetPalette,
    ringBitmap: Bitmap,
    statusLabel: String,
    statusColor: androidx.compose.ui.graphics.Color
) {
    val pctText = if (settings.showPercentages) WidgetSnapshotBuilder.formatPercent(snap.livePercentage) else "••%"
    when (tier) {
        WidgetSizeTier.SMALL_1X1 -> {
            Box(modifier = GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Image(
                    provider = ImageProvider(ringBitmap),
                    contentDescription = "Today's attendance $pctText",
                    modifier = GlanceModifier.size(48.dp)
                )
            }
        }
        WidgetSizeTier.WIDE_4X1 -> {
            Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Image(
                    provider = ImageProvider(ringBitmap),
                    contentDescription = "Attendance ring $pctText",
                    modifier = GlanceModifier.size(46.dp)
                )
                Spacer(GlanceModifier.width(10.dp))
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text("Live Attendance", style = TextStyle(color = ColorProvider(palette.textPrimary), fontSize = 12.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                    Text(
                        "${snap.livePresent}P • ${snap.liveAbsent}A • ${snap.liveOnDuty}OD • $statusLabel",
                        style = TextStyle(color = ColorProvider(palette.textSecondary), fontSize = 10.sp),
                        maxLines = 1
                    )
                }
                WidgetStatusChip(statusLabel, statusColor, palette)
            }
        }
        WidgetSizeTier.MEDIUM_2X2 -> {
            Column(modifier = GlanceModifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                WidgetHeaderRow(context, "Attendance", WidgetKind.LIVE_ATTENDANCE, palette, showRefresh = true)
                Box(modifier = GlanceModifier.defaultWeight().fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Image(provider = ImageProvider(ringBitmap), contentDescription = "Attendance $pctText", modifier = GlanceModifier.size(72.dp))
                }
                Text(
                    text = "${snap.livePresent}P • ${snap.liveAbsent}A • ${snap.liveOnDuty}OD",
                    style = TextStyle(color = ColorProvider(palette.textSecondary), fontSize = 9.sp),
                    maxLines = 1
                )
            }
        }
        WidgetSizeTier.LARGE_4X2, WidgetSizeTier.XLARGE_4X4 -> {
            Column(modifier = GlanceModifier.fillMaxSize()) {
                WidgetHeaderRow(
                    context = context,
                    title = "Live Attendance",
                    kind = WidgetKind.LIVE_ATTENDANCE,
                    palette = palette,
                    trailingText = if (settings.showLastUpdated) snap.updatedAtLabel else null
                )
                Spacer(GlanceModifier.height(6.dp))
                Row(modifier = GlanceModifier.fillMaxWidth().defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        provider = ImageProvider(ringBitmap),
                        contentDescription = "Attendance ring $pctText",
                        modifier = GlanceModifier.size(if (tier == WidgetSizeTier.XLARGE_4X4) 98.dp else 78.dp)
                    )
                    Spacer(GlanceModifier.width(12.dp))
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        WidgetStatusChip(statusLabel, statusColor, palette)
                        Spacer(GlanceModifier.height(4.dp))
                        Text(
                            text = if (snap.liveTotalMarked == 0) "No records marked today" else "${snap.liveTotalMarked} marks • ${snap.dateLabel}",
                            style = TextStyle(color = ColorProvider(palette.textSecondary), fontSize = 10.sp),
                            maxLines = 2
                        )
                        Spacer(GlanceModifier.height(6.dp))
                        Row(modifier = GlanceModifier.fillMaxWidth()) {
                            WidgetStatBox("Present", "${snap.livePresent}", palette.green, palette, GlanceModifier.defaultWeight())
                            Spacer(GlanceModifier.width(4.dp))
                            WidgetStatBox("Absent", "${snap.liveAbsent}", palette.red, palette, GlanceModifier.defaultWeight())
                            Spacer(GlanceModifier.width(4.dp))
                            WidgetStatBox("OD", "${snap.liveOnDuty}", palette.cyan, palette, GlanceModifier.defaultWeight())
                        }
                    }
                }
                if (tier == WidgetSizeTier.XLARGE_4X4) {
                    Spacer(GlanceModifier.height(8.dp))
                    Row(modifier = GlanceModifier.fillMaxWidth()) {
                        WidgetQuickActionChip(context, "Home", R.drawable.ic_widget_home, WidgetDeepLinkRoute.HOME, palette, modifier = GlanceModifier.defaultWeight())
                        Spacer(GlanceModifier.width(6.dp))
                        WidgetQuickActionChip(context, "Mark", R.drawable.ic_widget_mark, WidgetDeepLinkRoute.MARK, palette, periodId = snap.quickMarkTargetPeriodId, dateIso = snap.dateIso, tint = palette.green, modifier = GlanceModifier.defaultWeight())
                        Spacer(GlanceModifier.width(6.dp))
                        WidgetQuickActionChip(context, "Reports", R.drawable.ic_widget_reports, WidgetDeepLinkRoute.REPORTS_WEEKLY, palette, tint = palette.cyan, modifier = GlanceModifier.defaultWeight())
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 2. Quick Mark Attendance Widget (opens Mark Attendance; never modifies silently)
// ---------------------------------------------------------------------------
class QuickMarkWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickMarkWidget()
}

class QuickMarkWidget : GlanceAppWidget() {
    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition
    override val sizeMode: SizeMode = SizeMode.Responsive(WidgetSizeTier.RESPONSIVE_BUCKETS)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val rc = loadWidgetRenderContext(context, id)
        val snap = rc.snapshot
        val palette = rc.palette

        provideContent {
            val _rev = currentState<Preferences>()[WidgetScheduler.KEY_WIDGET_REVISION] ?: 0
            val tier = WidgetSizeTier.classify(LocalSize.current.width.value, LocalSize.current.height.value)
            val badgeColor = when (snap.quickMarkStatus) {
                QuickMarkStatus.SAVED -> palette.green
                QuickMarkStatus.LOCKED -> palette.cyan
                QuickMarkStatus.HOLIDAY -> palette.holiday
                QuickMarkStatus.NO_ROSTER -> palette.amber
                QuickMarkStatus.PENDING -> palette.amber
            }

            WidgetShell(
                context = context,
                palette = palette,
                route = WidgetDeepLinkRoute.MARK,
                periodId = snap.quickMarkTargetPeriodId,
                dateIso = snap.dateIso,
                paddingDp = if (tier == WidgetSizeTier.SMALL_1X1) 8.dp else 12.dp
            ) {
                if (rc.isLockedMasked) {
                    WidgetLockedPlaceholder("Quick Mark", tier, palette)
                } else if (tier == WidgetSizeTier.SMALL_1X1) {
                    Column(modifier = GlanceModifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_widget_mark),
                            contentDescription = "Open Mark Attendance (${snap.quickMarkStatus.label})",
                            colorFilter = ColorFilter.tint(ColorProvider(badgeColor)),
                            modifier = GlanceModifier.size(22.dp)
                        )
                        Text("Mark", style = TextStyle(color = ColorProvider(palette.textPrimary), fontSize = 9.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                    }
                } else if (tier == WidgetSizeTier.WIDE_4X1) {
                    Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_widget_mark),
                            contentDescription = "Mark Attendance",
                            colorFilter = ColorFilter.tint(ColorProvider(badgeColor)),
                            modifier = GlanceModifier.size(24.dp)
                        )
                        Spacer(GlanceModifier.width(10.dp))
                        Column(modifier = GlanceModifier.defaultWeight()) {
                            Text(
                                text = if (rc.settings.showClassDetails) snap.quickMarkPeriodLabel else "Today's Roll Call",
                                style = TextStyle(color = ColorProvider(palette.textPrimary), fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                            Text("Tap to open Mark Attendance", style = TextStyle(color = ColorProvider(palette.textSecondary), fontSize = 9.sp), maxLines = 1)
                        }
                        WidgetStatusChip(snap.quickMarkStatus.label, badgeColor, palette)
                    }
                } else {
                    Column(modifier = GlanceModifier.fillMaxSize()) {
                        WidgetHeaderRow(context, "Quick Mark", WidgetKind.QUICK_MARK, palette)
                        Spacer(GlanceModifier.defaultWeight())
                        Column {
                            WidgetStatusChip(snap.quickMarkStatus.label, badgeColor, palette)
                            Spacer(GlanceModifier.height(6.dp))
                            Text(
                                text = if (rc.settings.showClassDetails) snap.quickMarkPeriodLabel else "Today's Attendance",
                                style = TextStyle(color = ColorProvider(palette.textPrimary), fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                maxLines = 2
                            )
                            Text(
                                text = when (snap.quickMarkStatus) {
                                    QuickMarkStatus.SAVED -> "${snap.quickMarkSavedCount} marked • tap to review"
                                    QuickMarkStatus.LOCKED -> "Session locked • tap to view"
                                    QuickMarkStatus.HOLIDAY -> snap.holidayName.ifBlank { "Holiday configured" }
                                    QuickMarkStatus.NO_ROSTER -> "Add students to begin"
                                    QuickMarkStatus.PENDING -> "Not saved yet • tap to mark"
                                },
                                style = TextStyle(color = ColorProvider(palette.textSecondary), fontSize = 10.sp),
                                maxLines = 2
                            )
                        }
                        Spacer(GlanceModifier.defaultWeight())
                        val markIntent = WidgetDeepLinks.buildIntent(context, WidgetDeepLinkRoute.MARK, snap.quickMarkTargetPeriodId, snap.dateIso)
                        Box(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .cornerRadius(12.dp)
                                .background(ColorProvider(palette.accent))
                                .clickable(actionStartActivity(markIntent))
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Open Mark Attendance", style = TextStyle(color = ColorProvider(androidx.compose.ui.graphics.Color.White), fontSize = 11.sp, fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }
        }
    }

    override fun onCompositionError(context: Context, glanceId: GlanceId, appWidgetId: Int, throwable: Throwable) {
        fallbackCompositionErrorViews(context, appWidgetId, "Quick Mark Attendance")
    }
}

// ---------------------------------------------------------------------------
// 3. Weekly Attendance Widget
// ---------------------------------------------------------------------------
class WeeklyAttendanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeeklyAttendanceWidget()
}

class WeeklyAttendanceWidget : GlanceAppWidget() {
    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition
    override val sizeMode: SizeMode = SizeMode.Responsive(WidgetSizeTier.RESPONSIVE_BUCKETS)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val rc = loadWidgetRenderContext(context, id)
        val snap = rc.snapshot
        val palette = rc.palette
        val chartBitmap = WidgetChartBitmaps.renderWeeklyBarChart(
            context = context,
            days = snap.weeklyDays,
            threshold = snap.lowAttendanceThreshold,
            palette = palette,
            widthDp = 230f,
            heightDp = 92f
        )

        provideContent {
            val _rev = currentState<Preferences>()[WidgetScheduler.KEY_WIDGET_REVISION] ?: 0
            val tier = WidgetSizeTier.classify(LocalSize.current.width.value, LocalSize.current.height.value)
            val pctText = if (rc.settings.showPercentages) WidgetSnapshotBuilder.formatPercent(snap.weeklyPercentage) else "••%"
            val statusColor = palette.statusColor(snap.weeklyPercentage, snap.lowAttendanceThreshold)

            WidgetShell(context, palette, WidgetDeepLinkRoute.REPORTS_WEEKLY, paddingDp = if (tier == WidgetSizeTier.SMALL_1X1) 6.dp else 12.dp) {
                if (rc.isLockedMasked) {
                    WidgetLockedPlaceholder("Weekly", tier, palette)
                } else if (tier == WidgetSizeTier.SMALL_1X1) {
                    Column(modifier = GlanceModifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
                        Text(pctText, style = TextStyle(color = ColorProvider(statusColor), fontSize = 16.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                        Text("7-day", style = TextStyle(color = ColorProvider(palette.textSecondary), fontSize = 9.sp), maxLines = 1)
                    }
                } else if (tier == WidgetSizeTier.WIDE_4X1) {
                    Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text(pctText, style = TextStyle(color = ColorProvider(statusColor), fontSize = 18.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                            Text("7d avg", style = TextStyle(color = ColorProvider(palette.textSecondary), fontSize = 9.sp), maxLines = 1)
                        }
                        Spacer(GlanceModifier.width(10.dp))
                        Image(
                            provider = ImageProvider(chartBitmap),
                            contentDescription = "Weekly attendance chart $pctText",
                            modifier = GlanceModifier.defaultWeight().height(44.dp)
                        )
                    }
                } else {
                    Column(modifier = GlanceModifier.fillMaxSize()) {
                        WidgetHeaderRow(context, "Weekly Attendance", WidgetKind.WEEKLY_ATTENDANCE, palette, trailingText = "${snap.weeklyLoggedDays}d logged")
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(pctText, style = TextStyle(color = ColorProvider(statusColor), fontSize = 22.sp, fontWeight = FontWeight.Bold))
                            Spacer(GlanceModifier.width(8.dp))
                            Text(
                                text = if (snap.weeklyTotalMarked == 0) "No sessions yet" else "${snap.weeklyAttended}/${snap.weeklyTotalMarked} attended",
                                style = TextStyle(color = ColorProvider(palette.textSecondary), fontSize = 10.sp),
                                maxLines = 1
                            )
                        }
                        Spacer(GlanceModifier.height(6.dp))
                        Image(
                            provider = ImageProvider(chartBitmap),
                            contentDescription = "7-day attendance bar chart",
                            modifier = GlanceModifier.fillMaxWidth().defaultWeight()
                        )
                        if (tier == WidgetSizeTier.XLARGE_4X4 && rc.settings.showPercentages) {
                            Spacer(GlanceModifier.height(6.dp))
                            snap.weeklyDays.takeLast(4).forEach { d ->
                                Row(modifier = GlanceModifier.fillMaxWidth().padding(vertical = 2.dp)) {
                                    Text(d.label, style = TextStyle(color = ColorProvider(palette.textPrimary), fontSize = 10.sp, fontWeight = FontWeight.Bold), modifier = GlanceModifier.width(28.dp))
                                    Text(d.dateIso.takeLast(5), style = TextStyle(color = ColorProvider(palette.textSecondary), fontSize = 10.sp), modifier = GlanceModifier.defaultWeight())
                                    Text(
                                        text = if (d.percentage == null) "No data" else "${WidgetSnapshotBuilder.formatPercent(d.percentage)} (${d.attended}/${d.totalMarked})",
                                        style = TextStyle(color = ColorProvider(palette.statusColor(d.percentage, snap.lowAttendanceThreshold)), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onCompositionError(context: Context, glanceId: GlanceId, appWidgetId: Int, throwable: Throwable) {
        fallbackCompositionErrorViews(context, appWidgetId, "Weekly Attendance")
    }
}

// ---------------------------------------------------------------------------
// 4. Monthly Attendance Widget
// ---------------------------------------------------------------------------
class MonthlyAttendanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MonthlyAttendanceWidget()
}

class MonthlyAttendanceWidget : GlanceAppWidget() {
    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition
    override val sizeMode: SizeMode = SizeMode.Responsive(WidgetSizeTier.RESPONSIVE_BUCKETS)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val rc = loadWidgetRenderContext(context, id)
        val snap = rc.snapshot
        val palette = rc.palette
        val weekChart = WidgetChartBitmaps.renderMonthlyWeekChart(
            context = context,
            weeks = snap.monthlyWeeks,
            threshold = snap.lowAttendanceThreshold,
            palette = palette,
            widthDp = 230f,
            heightDp = 82f
        )
        val goalBar = WidgetChartBitmaps.renderProgressBar(
            context = context,
            progress = ((snap.monthlyPercentage ?: 0f) / snap.lowAttendanceThreshold.coerceAtLeast(1)).coerceIn(0f, 1f),
            startColor = palette.accent.toArgb(),
            endColor = palette.pink.toArgb(),
            trackColor = palette.trackArgb,
            widthDp = 220f,
            heightDp = 7f
        )

        provideContent {
            val _rev = currentState<Preferences>()[WidgetScheduler.KEY_WIDGET_REVISION] ?: 0
            val tier = WidgetSizeTier.classify(LocalSize.current.width.value, LocalSize.current.height.value)
            val pctText = if (rc.settings.showPercentages) WidgetSnapshotBuilder.formatPercent(snap.monthlyPercentage) else "••%"
            val trendLabel = snap.monthlyTrendDelta?.let { d ->
                val sign = if (d >= 0f) "+" else ""
                "$sign${"%.1f".format(d)}% vs prev"
            } ?: "Goal ${snap.lowAttendanceThreshold}%"
            val trendColor = when {
                snap.monthlyTrendDelta == null -> palette.textSecondary
                snap.monthlyTrendDelta >= 0f -> palette.green
                else -> palette.red
            }

            WidgetShell(context, palette, WidgetDeepLinkRoute.REPORTS_MONTHLY, paddingDp = if (tier == WidgetSizeTier.SMALL_1X1) 6.dp else 12.dp) {
                if (rc.isLockedMasked) {
                    WidgetLockedPlaceholder("Monthly", tier, palette)
                } else if (tier == WidgetSizeTier.SMALL_1X1) {
                    Column(modifier = GlanceModifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
                        Text(pctText, style = TextStyle(color = ColorProvider(palette.pink), fontSize = 15.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                        Text("Month", style = TextStyle(color = ColorProvider(palette.textSecondary), fontSize = 9.sp), maxLines = 1)
                    }
                } else if (tier == WidgetSizeTier.WIDE_4X1) {
                    Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = GlanceModifier.defaultWeight()) {
                            Text(snap.monthLabel, style = TextStyle(color = ColorProvider(palette.textSecondary), fontSize = 9.sp), maxLines = 1)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(pctText, style = TextStyle(color = ColorProvider(palette.textPrimary), fontSize = 18.sp, fontWeight = FontWeight.Bold))
                                Spacer(GlanceModifier.width(8.dp))
                                WidgetStatusChip(trendLabel, trendColor, palette)
                            }
                            Spacer(GlanceModifier.height(4.dp))
                            Image(provider = ImageProvider(goalBar), contentDescription = "Monthly goal progress", modifier = GlanceModifier.fillMaxWidth().height(6.dp))
                        }
                    }
                } else {
                    Column(modifier = GlanceModifier.fillMaxSize()) {
                        WidgetHeaderRow(context, snap.monthLabel, WidgetKind.MONTHLY_ATTENDANCE, palette)
                        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(pctText, style = TextStyle(color = ColorProvider(palette.textPrimary), fontSize = 22.sp, fontWeight = FontWeight.Bold), modifier = GlanceModifier.defaultWeight())
                            WidgetStatusChip(trendLabel, trendColor, palette)
                        }
                        Spacer(GlanceModifier.height(4.dp))
                        Image(provider = ImageProvider(goalBar), contentDescription = "Progress toward ${snap.lowAttendanceThreshold}% goal", modifier = GlanceModifier.fillMaxWidth().height(6.dp))
                        Spacer(GlanceModifier.height(6.dp))
                        Image(provider = ImageProvider(weekChart), contentDescription = "Monthly weekly breakdown chart", modifier = GlanceModifier.fillMaxWidth().defaultWeight())
                        if (tier != WidgetSizeTier.MEDIUM_2X2) {
                            Text(
                                text = "${snap.monthlyAttended}/${snap.monthlyTotalMarked} attended • ${snap.monthlyLoggedDays} days logged",
                                style = TextStyle(color = ColorProvider(palette.textSecondary), fontSize = 9.sp),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onCompositionError(context: Context, glanceId: GlanceId, appWidgetId: Int, throwable: Throwable) {
        fallbackCompositionErrorViews(context, appWidgetId, "Monthly Attendance")
    }
}
