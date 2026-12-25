package com.attendx.nova.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.model.ClassProfile
import com.attendx.nova.model.SecondaryRoute
import com.attendx.nova.ui.components.GlassCard
import com.attendx.nova.ui.components.StatusPill
import com.attendx.nova.ui.theme.AccentOption
import com.attendx.nova.ui.theme.AnimationMode
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.MonoNumericStyle
import com.attendx.nova.ui.theme.StatusAbsent
import com.attendx.nova.ui.theme.ThemeMode
import com.attendx.nova.viewmodel.AttendXUiState

@Composable
fun SettingsScreen(
    state: AttendXUiState,
    onUpdateProfile: (ClassProfile) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetAccent: (AccentOption) -> Unit,
    onSetAnimationMode: (AnimationMode) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleVoice: (Boolean) -> Unit,
    onSetThreshold: (Int) -> Unit,
    onOpenSecondary: (SecondaryRoute) -> Unit,
    onShareBackup: () -> Unit,
    onPreviewRestore: (String) -> String?,
    onApplyRestore: () -> Unit,
    onDismissRestore: () -> Unit,
    onEndSemesterReset: () -> Unit,
    onLoadSampleClass: () -> Unit,
    contentPadding: PaddingValues
) {
    val ext = LocalAttendXColors.current
    val context = LocalContext.current

    var showEditProfile by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var restoreText by remember { mutableStateOf("") }
    var restoreError by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        item {
            Column {
                Text("Profile & Settings", style = MaterialTheme.typography.headlineLarge, color = ext.textPrimary)
                Text("Appearance, alerts, data backup & preferences", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
            }
        }

        // Profile Card
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(ext.accentContainer)
                            .border(2.dp, ext.accent, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            state.profile.repName.split(" ").mapNotNull { it.firstOrNull()?.uppercase() }.take(2).joinToString("").ifBlank { "CR" },
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(state.profile.repName, style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                            StatusPill("Class Rep", ext.accent)
                        }
                        if (state.profile.repEmail.isNotBlank()) {
                            Text(state.profile.repEmail, style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                        }
                        Text(state.profile.classLabel, style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                    }
                    TextButton(onClick = { showEditProfile = true }) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" Edit")
                    }
                }
            }
        }

        // Appearance Card
        item {
            GlassCard {
                Text("APPEARANCE", style = MaterialTheme.typography.labelSmall, color = ext.accent)
                Spacer(Modifier.height(10.dp))
                Text("Theme", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ThemeMode.entries.forEach { mode ->
                        val selected = state.themeMode == mode
                        val swatchBg = when (mode) {
                            ThemeMode.DARK -> Color(0xFF1A0F2E)
                            ThemeMode.LIGHT -> Color(0xFFF3ECFA)
                            ThemeMode.AMOLED -> Color.Black
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) ext.accent.copy(alpha = 0.2f) else ext.subtleFill)
                                .border(1.5.dp, if (selected) ext.accent else ext.glassBorder, RoundedCornerShape(14.dp))
                                .clickable { onSetThemeMode(mode) }
                                .padding(10.dp)
                                .testTag("theme_${mode.name.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(28.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(swatchBg)
                                    .border(0.5.dp, ext.glassBorder, RoundedCornerShape(8.dp))
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(mode.label, style = MaterialTheme.typography.labelMedium, color = ext.textPrimary)
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text("Accent Color • ${state.accentOption.label}", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AccentOption.entries.forEach { opt ->
                        val selected = state.accentOption == opt
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(opt.primary)
                                .border(if (selected) 2.5.dp else 0.dp, Color.White, RoundedCornerShape(12.dp))
                                .clickable { onSetAccent(opt) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) Icon(Icons.Rounded.Check, contentDescription = opt.label, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text("Animation Level", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    AnimationMode.entries.forEach { mode ->
                        val selected = state.animationMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) ext.accentContainer else ext.subtleFill)
                                .clickable { onSetAnimationMode(mode) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(mode.label, style = MaterialTheme.typography.labelMedium, color = if (selected) Color.White else ext.textPrimary)
                        }
                    }
                }
            }
        }

        // Alerts & Feedback
        item {
            GlassCard {
                Text("ALERTS & FEEDBACK", style = MaterialTheme.typography.labelSmall, color = ext.accent)
                Spacer(Modifier.height(8.dp))
                SettingToggleRow("Sound Effects", "Chimes on attendance save", Icons.Rounded.VolumeUp, state.preferences.soundEnabled, onToggleSound)
                SettingToggleRow("Haptic Feedback", "Tactile tap on student status", Icons.Rounded.Vibration, state.preferences.hapticsEnabled, onToggleHaptics)
                SettingToggleRow("Voice Alerts", "Spoken cues preference", Icons.Rounded.RecordVoiceOver, state.preferences.voiceAlertsEnabled, onToggleVoice)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Notifications, contentDescription = null, tint = ext.accent, modifier = Modifier.size(18.dp))
                        Text("Low Attendance Warning", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                    }
                    Text("${state.preferences.lowAttendanceThreshold}%", style = MonoNumericStyle.copy(fontSize = 14.sp), color = ext.accent)
                }
                Slider(
                    value = state.preferences.lowAttendanceThreshold.toFloat(),
                    onValueChange = { onSetThreshold(it.toInt()) },
                    valueRange = 50f..95f
                )
            }
        }

        // Management Links
        item {
            GlassCard {
                Text("ACADEMIC & DATA", style = MaterialTheme.typography.labelSmall, color = ext.accent)
                Spacer(Modifier.height(6.dp))
                SettingLinkRow("Students Directory", "${state.students.size} students enrolled", Icons.Rounded.People) { onOpenSecondary(SecondaryRoute.STUDENTS) }
                SettingLinkRow("Faculty Directory", "${state.faculty.size} teaching staff", Icons.Rounded.School) { onOpenSecondary(SecondaryRoute.FACULTY) }
                SettingLinkRow("Holiday Calendar", "${state.holidays.size} holidays configured", Icons.Rounded.CalendarMonth) { onOpenSecondary(SecondaryRoute.HOLIDAYS) }
                SettingLinkRow("Export & Reports", "PDF, CSV, Markdown, JSON & TXT", Icons.Rounded.Download) { onOpenSecondary(SecondaryRoute.EXPORT) }
                SettingLinkRow("Backup Data (JSON)", "Export portable device backup", Icons.Rounded.Backup, onClick = onShareBackup)
                SettingLinkRow("Restore from JSON", "Validate & preview before applying", Icons.Rounded.Restore) { showRestoreDialog = true }
                SettingLinkRow("Load Sample Class", "Populate demo data for testing", Icons.Rounded.AutoAwesome, onClick = onLoadSampleClass)
            }
        }

        // About & Danger Zone
        item {
            GlassCard {
                Text("ABOUT & MAINTENANCE", style = MaterialTheme.typography.labelSmall, color = ext.accent)
                Spacer(Modifier.height(6.dp))
                SettingLinkRow("Share AttendX Nova", "Tell fellow Class Reps", Icons.Rounded.Share) {
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "AttendX Nova — Offline-first attendance, timetable & analytics manager for college class representatives.")
                    }
                    context.startActivity(Intent.createChooser(share, "Share AttendX Nova"))
                }
                SettingLinkRow("Privacy & Storage Policy", "Local-first • v1.0.0", Icons.Rounded.Policy) { showPrivacyDialog = true }
                SettingLinkRow("End Semester Reset", "Clear attendance logs safely", Icons.Rounded.DeleteForever, tint = StatusAbsent) { showResetConfirm = true }
            }
        }
    }

    if (showEditProfile) {
        EditProfileDialog(state.profile, onDismiss = { showEditProfile = false }) {
            onUpdateProfile(it)
            showEditProfile = false
        }
    }

    if (showRestoreDialog) {
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false; restoreError = null },
            title = { Text("Restore Backup JSON") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Paste your AttendX Nova backup JSON below to validate before applying.", style = MaterialTheme.typography.bodySmall)
                    if (restoreError != null) Text(restoreError!!, color = StatusAbsent, style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = restoreText,
                        onValueChange = { restoreText = it; restoreError = null },
                        label = { Text("Backup JSON") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val err = onPreviewRestore(restoreText)
                    if (err == null) showRestoreDialog = false else restoreError = err
                }) { Text("Validate") }
            },
            dismissButton = { TextButton(onClick = { showRestoreDialog = false }) { Text("Cancel") } }
        )
    }

    state.pendingRestoreData?.let { preview ->
        AlertDialog(
            onDismissRequest = onDismissRestore,
            title = { Text("Apply Validated Backup?") },
            text = {
                Text("This backup contains:\n• ${preview.students.size} students\n• ${preview.faculty.size} faculty\n• ${preview.periods.size} timetable periods\n• ${preview.sessions.size} attendance sessions\n\nApply to replace current local data?")
            },
            confirmButton = {
                Button(onClick = onApplyRestore) { Text("Restore Now") }
            },
            dismissButton = { TextButton(onClick = onDismissRestore) { Text("Cancel") } }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("End Semester Reset?") },
            text = { Text("This clears all saved attendance sessions for a fresh semester. Your student roster, faculty, and timetable remain intact. Consider backing up first.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = StatusAbsent),
                    onClick = { onEndSemesterReset(); showResetConfirm = false }
                ) { Text("Clear Sessions") }
            },
            dismissButton = { TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") } }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy & Storage") },
            text = {
                Text("AttendX Nova stores your class roster, attendance sessions, timetable, faculty directory, and holiday overrides locally on this device.\n\nNo personal student records are transmitted externally, no secrets or passwords are stored in backups, and any records from the initial prototype (attendx_native) are migrated non-destructively.")
            },
            confirmButton = { TextButton(onClick = { showPrivacyDialog = false }) { Text("OK") } }
        )
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val ext = LocalAttendXColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = ext.accent, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingLinkRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color = LocalAttendXColors.current.accent,
    onClick: () -> Unit
) {
    val ext = LocalAttendXColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = ext.textSecondary)
    }
}
