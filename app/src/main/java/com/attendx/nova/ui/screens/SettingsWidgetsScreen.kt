package com.attendx.nova.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.data.ScheduleDayStatus
import com.attendx.nova.ui.components.AttendXModalDialog
import com.attendx.nova.ui.components.FeedbackSeverity
import com.attendx.nova.ui.components.GlassCard
import com.attendx.nova.ui.components.SettingsInfoBanner
import com.attendx.nova.ui.components.SettingsSectionLabel
import com.attendx.nova.ui.components.SettingsSubpageScaffold
import com.attendx.nova.ui.components.StatusPill
import com.attendx.nova.ui.theme.AccentPink
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.MonoNumericStyle
import com.attendx.nova.ui.theme.StatusInfo
import com.attendx.nova.ui.theme.StatusLeave
import com.attendx.nova.ui.theme.StatusPresent
import com.attendx.nova.viewmodel.AttendXUiState
import com.attendx.nova.widget.WidgetDataSnapshot
import com.attendx.nova.widget.WidgetGlobalSettings
import com.attendx.nova.widget.WidgetInstanceConfig
import com.attendx.nova.widget.WidgetKind
import com.attendx.nova.widget.WidgetPalette
import com.attendx.nova.widget.WidgetPinHelper
import com.attendx.nova.widget.WidgetPreferencesStore
import com.attendx.nova.widget.WidgetScheduler
import com.attendx.nova.widget.WidgetSizeTier
import com.attendx.nova.widget.WidgetSnapshotBuilder
import com.attendx.nova.widget.WidgetThemeMode
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

@Composable
fun SettingsWidgetsScreen(
    state: AttendXUiState,
    onBack: () -> Unit,
    onFeedback: (String, FeedbackSeverity) -> Unit,
    contentPadding: PaddingValues
) {
    val context = LocalContext.current
    val ext = LocalAttendXColors.current
    val scope = rememberCoroutineScope()
    val prefsStore = remember(context) { WidgetPreferencesStore(context) }

    var globalSettings by remember { mutableStateOf(prefsStore.loadGlobalSettings()) }
    var selectedPreviewSize by remember { mutableStateOf(WidgetSizeTier.MEDIUM_2X2) }
    var activeInstances by remember { mutableStateOf(WidgetScheduler.listActiveInstances(context)) }
    var instanceConfigs by remember {
        mutableStateOf(activeInstances.associate { (_, id) -> id to prefsStore.loadInstanceConfig(id) })
    }
    var showManualAddDialog by remember { mutableStateOf<WidgetKind?>(null) }
    val pinSupported = remember(context) { WidgetPinHelper.isPinSupported(context) }

    val previewSnapshot = remember(state.students.size, state.periods, state.holidays, state.sessions, state.preferences, state.securityState.pinConfigured, state.sessionUnlockedInMemory) {
        WidgetSnapshotBuilder.build(
            rosterCount = state.students.size,
            periods = state.periods,
            holidays = state.holidays,
            sessions = state.sessions,
            preferences = state.preferences,
            isPinConfigured = state.securityState.pinConfigured,
            isSessionUnlocked = true, // Preview shows live unlocked layout clearly unless user previews locked mode below
            date = LocalDate.now(),
            time = LocalTime.now()
        )
    }

    var previewLocked by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        activeInstances = WidgetScheduler.listActiveInstances(context)
        instanceConfigs = activeInstances.associate { (_, id) -> id to prefsStore.loadInstanceConfig(id) }
    }

    fun updateGlobal(transform: WidgetGlobalSettings.() -> WidgetGlobalSettings) {
        val updated = globalSettings.transform()
        globalSettings = updated
        prefsStore.saveGlobalSettings(updated)
        WidgetScheduler.notifyDataChanged(context)
    }

    fun updateInstance(kind: WidgetKind, updated: WidgetInstanceConfig) {
        prefsStore.saveInstanceConfig(updated)
        instanceConfigs = instanceConfigs + (updated.appWidgetId to updated)
        scope.launch {
            runCatching { WidgetScheduler.refreshSingleWidget(context, kind, updated.appWidgetId) }
        }
    }

    val effectivePreviewTheme = globalSettings.themeMode.resolve(state.themeMode)
    val previewPalette = remember(effectivePreviewTheme) { WidgetPalette.forTheme(effectivePreviewTheme) }

    SettingsSubpageScaffold(
        title = "Widgets",
        subtitle = "Home-screen previews, themes & privacy",
        onBack = onBack,
        contentPadding = contentPadding,
        badge = "8 Widgets",
        badgeColor = ext.accent,
        testTag = "settings_widgets_screen",
        trailing = {
            OutlinedButton(
                onClick = {
                    WidgetScheduler.notifyDataChanged(context)
                    activeInstances = WidgetScheduler.listActiveInstances(context)
                    onFeedback("Refreshing all home-screen widgets", FeedbackSeverity.INFO)
                },
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("widgets_refresh_all_button")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Refresh", fontSize = 12.sp)
            }
        }
    ) {
        item(key = "widgets_guide") {
            SettingsInfoBanner(
                text = if (pinSupported) {
                    "How to add widgets: Tap “Add to Home” on any widget below, or touch and hold your home screen → Widgets → AttendX Nova. Resize any placed widget across 1×1, 2×2, 4×1, 4×2 and 4×4."
                } else {
                    "How to add widgets: Your launcher does not support one-tap pinning. Touch and hold your home screen → Widgets → AttendX Nova, then drag any widget onto your screen."
                },
                icon = Icons.Rounded.Info,
                tint = StatusInfo
            )
        }

        item(key = "widgets_theme_section") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsSectionLabel("Widget Theme")
                GlassCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WidgetThemeMode.entries.forEach { mode ->
                            val selected = globalSettings.themeMode == mode
                            Box(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) ext.accent.copy(alpha = 0.24f) else ext.subtleFill)
                                    .border(
                                        1.dp,
                                        if (selected) ext.accent else ext.glassBorder,
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clickable { updateGlobal { copy(themeMode = mode) } }
                                    .padding(horizontal = 14.dp)
                                    .testTag("widget_theme_${mode.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) ext.accent else ext.textPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "widgets_privacy_section") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsSectionLabel("Privacy & Content Controls")
                GlassCard {
                    WidgetToggleRow(
                        title = "Hide details while app is locked",
                        subtitle = "Masks percentages and schedule behind a lock screen card until unlocked",
                        checked = globalSettings.hideDetailsWhenLocked,
                        testTag = "widget_toggle_hide_locked",
                        onCheckedChange = { updateGlobal { copy(hideDetailsWhenLocked = it) } }
                    )
                    HorizontalDivider(color = ext.glassBorder.copy(alpha = 0.45f), modifier = Modifier.padding(vertical = 8.dp))
                    WidgetToggleRow(
                        title = "Show attendance percentages",
                        subtitle = "Display live, weekly and monthly percentage numbers",
                        checked = globalSettings.showPercentages,
                        testTag = "widget_toggle_percentages",
                        onCheckedChange = { updateGlobal { copy(showPercentages = it) } }
                    )
                    HorizontalDivider(color = ext.glassBorder.copy(alpha = 0.45f), modifier = Modifier.padding(vertical = 8.dp))
                    WidgetToggleRow(
                        title = "Show class subjects & schedule",
                        subtitle = "Display period titles and times on schedule widgets",
                        checked = globalSettings.showClassDetails,
                        testTag = "widget_toggle_class_details",
                        onCheckedChange = { updateGlobal { copy(showClassDetails = it) } }
                    )
                    HorizontalDivider(color = ext.glassBorder.copy(alpha = 0.45f), modifier = Modifier.padding(vertical = 8.dp))
                    WidgetToggleRow(
                        title = "Show faculty names",
                        subtitle = "Off by default to keep names private on the launcher",
                        checked = globalSettings.showFacultyNames,
                        testTag = "widget_toggle_faculty_names",
                        onCheckedChange = { updateGlobal { copy(showFacultyNames = it) } }
                    )
                    HorizontalDivider(color = ext.glassBorder.copy(alpha = 0.45f), modifier = Modifier.padding(vertical = 8.dp))
                    WidgetToggleRow(
                        title = "Show last updated time",
                        subtitle = "Display the latest refresh timestamp on supported sizes",
                        checked = globalSettings.showLastUpdated,
                        testTag = "widget_toggle_last_updated",
                        onCheckedChange = { updateGlobal { copy(showLastUpdated = it) } }
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = StatusPresent, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Student names, phone numbers, emails and credentials are never shown on widgets.",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.textSecondary
                        )
                    }
                }
            }
        }

        item(key = "widgets_preview_controls") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsSectionLabel("Widget Previews")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WidgetSizeTier.entries.forEach { size ->
                        val active = selectedPreviewSize == size
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) AccentPink.copy(alpha = 0.22f) else ext.subtleFill)
                                .border(1.dp, if (active) AccentPink else ext.glassBorder, RoundedCornerShape(14.dp))
                                .clickable { selectedPreviewSize = size }
                                .padding(horizontal = 14.dp)
                                .testTag("widget_preview_size_${size.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(size.label, style = MaterialTheme.typography.labelLarge, color = if (active) AccentPink else ext.textPrimary)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (previewLocked) StatusLeave.copy(alpha = 0.22f) else ext.subtleFill)
                            .border(1.dp, if (previewLocked) StatusLeave else ext.glassBorder, RoundedCornerShape(14.dp))
                            .clickable { previewLocked = !previewLocked }
                            .padding(horizontal = 12.dp)
                            .testTag("widget_preview_locked_toggle"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = if (previewLocked) StatusLeave else ext.textSecondary, modifier = Modifier.size(15.dp))
                            Text(if (previewLocked) "Locked View" else "Preview Lock", style = MaterialTheme.typography.labelMedium, color = if (previewLocked) StatusLeave else ext.textPrimary)
                        }
                    }
                }
            }
        }

        WidgetKind.entries.forEach { kind ->
            item(key = "widget_card_${kind.id}") {
                GlassCard(modifier = Modifier.testTag("widget_catalog_${kind.id}")) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(kind.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = ext.textPrimary)
                            Text(kind.subtitle, style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                        }
                        StatusPill(text = "Default ${kind.defaultSizeLabel}", color = ext.accent)
                    }

                    Spacer(Modifier.height(10.dp))

                    LiveWidgetPreviewBox(
                        kind = kind,
                        sizeTier = selectedPreviewSize,
                        snapshot = previewSnapshot,
                        settings = globalSettings,
                        palette = previewPalette,
                        forceLocked = previewLocked && globalSettings.hideDetailsWhenLocked
                    )

                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Supported sizes: ${kind.supportedSizesLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.textSecondary
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            val pinned = WidgetPinHelper.requestPin(context, kind)
                            if (pinned) {
                                onFeedback("Launcher prompt opened for ${kind.title}", FeedbackSeverity.SUCCESS)
                            } else {
                                showManualAddDialog = kind
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ext.accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("widget_pin_${kind.id}")
                    ) {
                        Icon(Icons.Rounded.AddToHomeScreen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Add to Home Screen")
                    }
                }
            }
        }

        item(key = "widgets_active_instances") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsSectionLabel("Active Home-Screen Instances (${activeInstances.size})")
                if (activeInstances.isEmpty()) {
                    GlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.Widgets, contentDescription = null, tint = ext.textSecondary)
                            Text(
                                text = "No AttendX Nova widgets are placed yet. Once added, each widget instance can use its own theme and privacy settings here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textSecondary
                            )
                        }
                    }
                } else {
                    activeInstances.forEach { (kind, widgetId) ->
                        val cfg = instanceConfigs[widgetId] ?: WidgetInstanceConfig(appWidgetId = widgetId)
                        GlassCard(modifier = Modifier.testTag("widget_instance_$widgetId")) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${kind.title} (#$widgetId)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = ext.textPrimary)
                                    Text(if (cfg.useCustomSettings) "Custom override active" else "Using global defaults", style = MaterialTheme.typography.labelSmall, color = ext.textSecondary)
                                }
                                Switch(
                                    checked = cfg.useCustomSettings,
                                    onCheckedChange = { enabled ->
                                        updateInstance(kind, cfg.copy(useCustomSettings = enabled))
                                    }
                                )
                            }
                            if (cfg.useCustomSettings) {
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    WidgetThemeMode.entries.forEach { mode ->
                                        val selected = cfg.themeMode == mode
                                        Box(
                                            modifier = Modifier
                                                .height(40.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (selected) ext.accent.copy(alpha = 0.25f) else ext.subtleFill)
                                                .border(1.dp, if (selected) ext.accent else ext.glassBorder, RoundedCornerShape(10.dp))
                                                .clickable { updateInstance(kind, cfg.copy(themeMode = mode)) }
                                                .padding(horizontal = 10.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(mode.label, style = MaterialTheme.typography.labelSmall, color = if (selected) ext.accent else ext.textPrimary)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                WidgetToggleRow(
                                    title = "Hide when locked",
                                    subtitle = "Independent privacy override",
                                    checked = cfg.hideDetailsWhenLocked,
                                    onCheckedChange = { updateInstance(kind, cfg.copy(hideDetailsWhenLocked = it)) }
                                )
                                WidgetToggleRow(
                                    title = "Show percentages",
                                    subtitle = "Toggle numeric percentages for this widget",
                                    checked = cfg.showPercentages,
                                    onCheckedChange = { updateInstance(kind, cfg.copy(showPercentages = it)) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    showManualAddDialog?.let { kind ->
        AttendXModalDialog(
            title = "Add ${kind.title}",
            severity = FeedbackSeverity.INFO,
            confirmLabel = "Got it",
            onConfirm = { showManualAddDialog = null },
            onDismiss = { showManualAddDialog = null }
        ) {
            Text(
                "This launcher doesn’t support automatic widget pinning. Add it manually in 3 quick steps:",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.textPrimary
            )
            Text(
                "1. Return to your phone’s home screen.\n2. Touch and hold an empty area, then tap Widgets.\n3. Find AttendX Nova and drag “${kind.title}” onto your screen.",
                style = MaterialTheme.typography.bodySmall,
                color = ext.textSecondary
            )
        }
    }
}

@Composable
private fun WidgetToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String? = null
) {
    val ext = LocalAttendXColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = ext.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = ext.textSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun LiveWidgetPreviewBox(
    kind: WidgetKind,
    sizeTier: WidgetSizeTier,
    snapshot: WidgetDataSnapshot,
    settings: WidgetGlobalSettings,
    palette: WidgetPalette,
    forceLocked: Boolean
) {
    val previewHeight = when (sizeTier) {
        WidgetSizeTier.SMALL_1X1 -> 74.dp
        WidgetSizeTier.WIDE_4X1 -> 72.dp
        WidgetSizeTier.MEDIUM_2X2 -> 124.dp
        WidgetSizeTier.LARGE_4X2 -> 132.dp
        WidgetSizeTier.XLARGE_4X4 -> 186.dp
    }
    val previewWidthFraction = when (sizeTier) {
        WidgetSizeTier.SMALL_1X1 -> 0.34f
        WidgetSizeTier.MEDIUM_2X2 -> 0.56f
        else -> 1f
    }

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .fillMaxWidth(previewWidthFraction)
                .height(previewHeight)
                .clip(RoundedCornerShape(20.dp))
                .background(Brush.linearGradient(listOf(Color(palette.backgroundArgb), Color(palette.backgroundEndArgb))))
                .border(1.dp, palette.border, RoundedCornerShape(20.dp))
                .padding(12.dp)
        ) {
            if (forceLocked) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = palette.accent, modifier = Modifier.size(22.dp))
                    if (sizeTier != WidgetSizeTier.SMALL_1X1) {
                        Spacer(Modifier.height(4.dp))
                        Text(kind.title, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary, maxLines = 1)
                        Text("Unlock to view details", fontSize = 9.sp, color = palette.textSecondary, maxLines = 1)
                    }
                }
            } else {
                val pctText = if (settings.showPercentages) WidgetSnapshotBuilder.formatPercent(snapshot.livePercentage) else "••%"
                when (kind) {
                    WidgetKind.LIVE_ATTENDANCE, WidgetKind.DASHBOARD -> {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.align(Alignment.CenterStart)) {
                            MiniRingPreview(
                                percent = if (settings.showPercentages) snapshot.livePercentage else null,
                                label = pctText,
                                color = palette.statusColor(snapshot.livePercentage, snapshot.lowAttendanceThreshold),
                                track = Color(palette.trackArgb),
                                textColor = palette.textPrimary
                            )
                            if (sizeTier != WidgetSizeTier.SMALL_1X1) {
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(kind.title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary, maxLines = 1)
                                    Text(
                                        "${snapshot.livePresent}P • ${snapshot.liveAbsent}A • ${snapshot.liveOnDuty}OD",
                                        style = MonoNumericStyle.copy(fontSize = 10.sp),
                                        color = palette.textSecondary,
                                        maxLines = 1
                                    )
                                    if (kind == WidgetKind.DASHBOARD && (sizeTier == WidgetSizeTier.LARGE_4X2 || sizeTier == WidgetSizeTier.XLARGE_4X4)) {
                                        Text(snapshot.classStatusShortLabel, fontSize = 10.sp, color = palette.accent, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                    WidgetKind.TODAY_SCHEDULE, WidgetKind.NEXT_CLASS -> {
                        Column(modifier = Modifier.align(Alignment.CenterStart), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            if (snapshot.scheduleStatus == ScheduleDayStatus.AFTER_CLASS) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = palette.green, modifier = Modifier.size(22.dp))
                                if (sizeTier != WidgetSizeTier.SMALL_1X1) {
                                    Text("Classes Ended", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                                    Text("All classes completed for today", fontSize = 9.sp, color = palette.textSecondary)
                                }
                            } else {
                                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = palette.cyan, modifier = Modifier.size(18.dp))
                                Text(
                                    text = if (settings.showClassDetails) (snapshot.currentPeriod?.subject ?: snapshot.nextClass?.subject ?: snapshot.classStatusShortLabel) else snapshot.classStatusShortLabel,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (sizeTier != WidgetSizeTier.SMALL_1X1) {
                                    Text(snapshot.classStatusShortLabel, fontSize = 9.sp, color = palette.textSecondary, maxLines = 1)
                                }
                            }
                        }
                    }
                    WidgetKind.QUICK_MARK -> {
                        Column(modifier = Modifier.align(Alignment.CenterStart), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            StatusPill(text = snapshot.quickMarkStatus.label, color = if (snapshot.quickMarkStatus.name == "SAVED") palette.green else palette.amber)
                            if (sizeTier != WidgetSizeTier.SMALL_1X1) {
                                Text(if (settings.showClassDetails) snapshot.quickMarkPeriodLabel else "Roll Call", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary, maxLines = 1)
                                Text("Opens Mark Attendance", fontSize = 9.sp, color = palette.textSecondary, maxLines = 1)
                            }
                        }
                    }
                    WidgetKind.WEEKLY_ATTENDANCE, WidgetKind.MONTHLY_ATTENDANCE -> {
                        val value = if (kind == WidgetKind.WEEKLY_ATTENDANCE) snapshot.weeklyPercentage else snapshot.monthlyPercentage
                        val bars = if (kind == WidgetKind.WEEKLY_ATTENDANCE) snapshot.weeklyDays.map { it.percentage } else snapshot.monthlyWeeks.map { it.percentage }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(if (settings.showPercentages) WidgetSnapshotBuilder.formatPercent(value) else "••%", style = MonoNumericStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold), color = palette.textPrimary)
                            if (sizeTier != WidgetSizeTier.SMALL_1X1) {
                                Canvas(modifier = Modifier.fillMaxWidth().height(if (sizeTier == WidgetSizeTier.WIDE_4X1) 20.dp else 44.dp)) {
                                    val count = bars.size.coerceAtLeast(1)
                                    val slot = size.width / count
                                    val barW = slot * 0.5f
                                    bars.forEachIndexed { idx, p ->
                                        val x = slot * idx + (slot - barW) / 2f
                                        drawRoundRect(Color(palette.trackArgb), Offset(x, 0f), Size(barW, size.height), CornerRadius(4f, 4f))
                                        if (p != null) {
                                            val h = size.height * (p / 100f).coerceIn(0.1f, 1f)
                                            drawRoundRect(if (kind == WidgetKind.WEEKLY_ATTENDANCE) palette.cyan else palette.pink, Offset(x, size.height - h), Size(barW, h), CornerRadius(4f, 4f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    WidgetKind.STREAK -> {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.align(Alignment.CenterStart)) {
                            Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = palette.amber, modifier = Modifier.size(24.dp))
                            Spacer(Modifier.width(6.dp))
                            Column {
                                Text("${snapshot.currentStreak}d", style = MonoNumericStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold), color = palette.amber)
                                if (sizeTier != WidgetSizeTier.SMALL_1X1) {
                                    Text("Best ${snapshot.bestStreak}d", fontSize = 9.sp, color = palette.textSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniRingPreview(
    percent: Float?,
    label: String,
    color: Color,
    track: Color,
    textColor: Color
) {
    Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(48.dp)) {
            val stroke = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
            drawArc(track, 0f, 360f, false, style = stroke)
            if (percent != null && percent > 0f) {
                drawArc(color, -90f, (percent / 100f).coerceIn(0f, 1f) * 360f, false, style = stroke)
            }
        }
        Text(label, style = MonoNumericStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = textColor)
    }
}
