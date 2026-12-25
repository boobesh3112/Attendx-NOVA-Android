package com.attendx.nova.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.data.BackupReminderFrequency
import com.attendx.nova.data.StorageBreakdown
import com.attendx.nova.data.StorageCalculator
import com.attendx.nova.ui.components.EmptyStateCard
import com.attendx.nova.ui.components.GlassCard
import com.attendx.nova.ui.components.SettingsIconTile
import com.attendx.nova.ui.components.SettingsInfoBanner
import com.attendx.nova.ui.components.SettingsSectionLabel
import com.attendx.nova.ui.components.SettingsSubpageScaffold
import com.attendx.nova.ui.components.StatusPill
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.MonoNumericStyle
import com.attendx.nova.ui.theme.StatusAbsent
import com.attendx.nova.ui.theme.StatusInfo
import com.attendx.nova.ui.theme.StatusLeave
import com.attendx.nova.ui.theme.StatusPresent
import com.attendx.nova.viewmodel.AttendXUiState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Data & Backup subpage matching Reference Image 11.
 * Honestly labels backups as unencrypted portable JSON (never claims encrypted .attbx).
 * Supports document picker restore, paste JSON restore, validation preview, reminder schedule,
 * real Backup History, Edit Timetable link, and guarded End Semester confirmation.
 */
@Composable
fun SettingsDataBackupScreen(
    state: AttendXUiState,
    estimatedBackupBytes: Long,
    onBack: () -> Unit,
    onOpenTimetable: () -> Unit,
    onShareBackup: () -> Unit,
    onPreviewRestore: (String) -> String?,
    onApplyRestore: () -> Unit,
    onDismissRestore: () -> Unit,
    onSetBackupReminder: (BackupReminderFrequency) -> Unit,
    onEndSemesterReset: () -> Unit,
    contentPadding: PaddingValues
) {
    val ext = LocalAttendXColors.current
    val context = LocalContext.current

    var showRestoreDialog by remember { mutableStateOf(false) }
    var restoreText by remember { mutableStateOf("") }
    var restoreError by remember { mutableStateOf<String?>(null) }
    var showEndSemesterDialog by remember { mutableStateOf(false) }
    var endSemesterConfirmed by remember { mutableStateOf(false) }

    val jsonPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val content = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: error("Unable to open the selected file.")
            val err = onPreviewRestore(content)
            if (err != null) {
                restoreText = ""
                restoreError = err
                showRestoreDialog = true
            }
        }.onFailure { e ->
            restoreError = e.message ?: "Could not read selected backup file."
            showRestoreDialog = true
        }
    }

    val reminder = BackupReminderFrequency.fromId(state.preferences.backupReminderFrequency)
    val isReminderDue = reminder.isDue(state.preferences.lastBackupAtMs, System.currentTimeMillis())
    val lastBackupText = remember(state.preferences.lastBackupAtMs) {
        if (state.preferences.lastBackupAtMs <= 0L) "No backup yet"
        else Instant.ofEpochMilli(state.preferences.lastBackupAtMs)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("MMM d, yyyy • HH:mm"))
    }

    SettingsSubpageScaffold(
        title = "Data & Backup",
        subtitle = "Portable JSON backup, restore & semester reset",
        onBack = onBack,
        contentPadding = contentPadding,
        testTag = "settings_data_backup_screen"
    ) {
        // Edit Timetable shortcut
        item {
            GlassCard(onClick = onOpenTimetable, modifier = Modifier.testTag("backup_edit_timetable")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingsIconTile(Icons.Rounded.CalendarMonth, tint = ext.accent, size = 44.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Edit Timetable", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                        Text("${state.periods.size} period slot(s) configured across Mon–Sat", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                    }
                    StatusPill("Open", ext.accent)
                }
            }
        }

        // Backup Data (Honest JSON format)
        item {
            SettingsSectionLabel("Backup & Restore")
            Spacer(Modifier.height(6.dp))
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingsIconTile(Icons.Rounded.Backup, tint = StatusPresent, size = 44.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("JSON Backup Snapshot", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                        Text("Last backup: $lastBackupText", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                    }
                    StatusPill("JSON", StatusPresent)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    MiniStatBadge("Students", "${state.students.size}", Modifier.weight(1f))
                    MiniStatBadge("Sessions", "${state.sessions.size}", Modifier.weight(1f))
                    MiniStatBadge("Est. Size", StorageCalculator.formatByteSize(estimatedBackupBytes), Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onShareBackup,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.accentContainer, contentColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("backup_create_now_button")
                ) {
                    Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Backup Data (JSON)")
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { jsonPickerLauncher.launch(arrayOf("application/json", "text/plain")) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("backup_pick_file_button")
                    ) {
                        Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open File")
                    }
                    OutlinedButton(
                        onClick = { restoreError = null; showRestoreDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("backup_restore_paste_button")
                    ) {
                        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Paste JSON")
                    }
                }
                Spacer(Modifier.height(10.dp))
                SettingsInfoBanner(
                    tint = StatusInfo,
                    text = "Backups use plain structured JSON (not encrypted .attbx) for portability. " +
                        "Local profile photos are excluded. Keep exported files in a trusted location before sharing or resetting."
                )
            }
        }

        // Backup Reminder
        item {
            SettingsSectionLabel("Backup Reminder")
            Spacer(Modifier.height(6.dp))
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = if (isReminderDue) StatusLeave else ext.accent, modifier = Modifier.size(20.dp))
                    Text("Reminder Cadence", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary, modifier = Modifier.weight(1f))
                    StatusPill(
                        text = if (reminder == BackupReminderFrequency.NEVER) "Off" else if (isReminderDue) "Due" else "Up to date",
                        color = if (reminder == BackupReminderFrequency.NEVER) ext.textSecondary else if (isReminderDue) StatusLeave else StatusPresent
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    BackupReminderFrequency.entries.forEach { freq ->
                        val active = freq == reminder
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) ext.accentContainer else ext.subtleFill)
                                .border(1.dp, if (active) ext.accent else ext.glassBorder, RoundedCornerShape(12.dp))
                                .clickable { onSetBackupReminder(freq) }
                                .testTag("backup_reminder_${freq.id.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = freq.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) Color.White else ext.textPrimary
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Status is calculated locally from your last JSON backup timestamp. Background push reminders are not scheduled yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textSecondary
                )
            }
        }

        // Backup History (real events only)
        item {
            SettingsSectionLabel("Backup History")
            Spacer(Modifier.height(6.dp))
            if (state.backupHistory.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.History,
                    title = "No Backup History",
                    message = "Create or restore a JSON backup to record verified history entries here."
                )
            } else {
                GlassCard(contentPadding = PaddingValues(14.dp)) {
                    val fmt = remember { DateTimeFormatter.ofPattern("MMM d, yyyy • HH:mm") }
                    state.backupHistory.forEachIndexed { idx, entry ->
                        if (idx > 0) {
                            HorizontalDivider(color = ext.glassBorder.copy(alpha = 0.35f), modifier = Modifier.padding(vertical = 8.dp))
                        }
                        val dt = Instant.ofEpochMilli(entry.timestampMs).atZone(ZoneId.systemDefault()).format(fmt)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (entry.action == "RESTORE") "Restored ${entry.format} Backup" else "Created ${entry.format} Backup",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ext.textPrimary
                                )
                                Text(
                                    "$dt • ${entry.studentsCount} stu, ${entry.sessionsCount} sess",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ext.textSecondary
                                )
                            }
                            Text(
                                text = StorageCalculator.formatByteSize(entry.sizeBytes),
                                style = MonoNumericStyle.copy(fontSize = 11.sp),
                                color = ext.accent
                            )
                        }
                    }
                }
            }
        }

        // End Semester Reset
        item {
            SettingsSectionLabel("End Semester", color = StatusAbsent)
            Spacer(Modifier.height(6.dp))
            GlassCard(
                borderColor = StatusAbsent.copy(alpha = 0.45f),
                containerColor = StatusAbsent.copy(alpha = 0.08f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingsIconTile(Icons.Rounded.DeleteForever, tint = StatusAbsent, size = 44.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("End Semester Reset", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                        Text("Clear active attendance logs while keeping roster, faculty & timetable", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { endSemesterConfirmed = false; showEndSemesterDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, StatusAbsent.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("backup_end_semester_button")
                ) {
                    Text("Review & End Semester", color = StatusAbsent)
                }
            }
        }
    }

    if (showRestoreDialog) {
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false; restoreError = null },
            title = { Text("Restore JSON Backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Paste your AttendX Nova JSON backup below to validate before applying.", style = MaterialTheme.typography.bodySmall)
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
                }) { Text("Validate & Preview") }
            },
            dismissButton = { TextButton(onClick = { showRestoreDialog = false; restoreError = null }) { Text("Cancel") } }
        )
    }

    state.pendingRestoreData?.let { preview ->
        AlertDialog(
            onDismissRequest = onDismissRestore,
            title = { Text("Apply Validated Backup?") },
            text = {
                Text(
                    "This JSON backup contains:\n" +
                        "• ${preview.students.size} students\n" +
                        "• ${preview.faculty.size} faculty\n" +
                        "• ${preview.periods.size} timetable periods\n" +
                        "• ${preview.sessions.size} attendance sessions\n\n" +
                        "Applying replaces current local records atomically. Your local profile photo file is preserved."
                )
            },
            confirmButton = {
                Button(
                    onClick = onApplyRestore,
                    colors = ButtonDefaults.buttonColors(containerColor = ext.accentContainer, contentColor = Color.White)
                ) { Text("Restore Now") }
            },
            dismissButton = { TextButton(onClick = onDismissRestore) { Text("Cancel") } }
        )
    }

    if (showEndSemesterDialog) {
        AlertDialog(
            onDismissRequest = { showEndSemesterDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = StatusAbsent)
                    Text("End Semester Reset?")
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Review exactly what happens before confirming:", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text("• Cleared: ${state.sessions.size} attendance session(s) and activity logs.", style = MaterialTheme.typography.bodySmall)
                    Text("• Retained: ${state.students.size} student(s), ${state.faculty.size} faculty, ${state.periods.size} timetable slot(s), holidays, and profile.", style = MaterialTheme.typography.bodySmall)
                    Text("• Recovery: Cleared attendance cannot be recovered unless you export a JSON backup first.", style = MaterialTheme.typography.bodySmall, color = StatusLeave)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { endSemesterConfirmed = !endSemesterConfirmed },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = endSemesterConfirmed, onCheckedChange = { endSemesterConfirmed = it })
                        Text("I understand attendance logs will be permanently cleared.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = endSemesterConfirmed,
                    colors = ButtonDefaults.buttonColors(containerColor = StatusAbsent, contentColor = Color.White),
                    onClick = {
                        showEndSemesterDialog = false
                        onEndSemesterReset()
                    }
                ) { Text("Clear Attendance") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { showEndSemesterDialog = false; onShareBackup() }) { Text("Backup First") }
                    TextButton(onClick = { showEndSemesterDialog = false }) { Text("Cancel") }
                }
            }
        )
    }
}

/**
 * Storage subpage matching Reference Image 12.
 * Reports REAL measured bytes from SharedPreferences JSON payloads, local avatar file,
 * and temporary exports cache — with NO fake 5 MB quota and strictly scoped cache clearing.
 */
@Composable
fun SettingsStorageScreen(
    breakdown: StorageBreakdown,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onClearExportCache: () -> Unit,
    contentPadding: PaddingValues
) {
    val ext = LocalAttendXColors.current
    var showClearConfirm by remember { mutableStateOf(false) }
    val denom = breakdown.totalBytes.coerceAtLeast(1L).toFloat()

    SettingsSubpageScaffold(
        title = "Storage",
        subtitle = "On-device footprint & temporary cache",
        onBack = onBack,
        contentPadding = contentPadding,
        testTag = "settings_storage_screen"
    ) {
        // Total Usage Summary + Proportional Bar
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SettingsIconTile(Icons.Rounded.Storage, tint = StatusInfo, size = 44.dp)
                        Column {
                            Text("Storage Usage", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                            Text("Measured local app data", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                        }
                    }
                    Text(
                        text = StorageCalculator.formatByteSize(breakdown.totalBytes),
                        style = MonoNumericStyle.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                        color = ext.accent
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(CircleShape)
                        .background(ext.subtleFill)
                ) {
                    breakdown.categories.forEach { cat ->
                        val frac = (cat.bytes.toFloat() / denom).coerceAtLeast(0f)
                        if (frac > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(frac)
                                    .height(12.dp)
                                    .background(Color(cat.colorHex))
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Android does not enforce a fixed 5 MB app quota here. Totals reflect exact UTF-8 payload sizes and local files.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textSecondary
                )
            }
        }

        // Per-category real breakdown
        item {
            SettingsSectionLabel("Measured Breakdown")
            Spacer(Modifier.height(6.dp))
            GlassCard(contentPadding = PaddingValues(14.dp)) {
                breakdown.categories.forEachIndexed { idx, cat ->
                    if (idx > 0) {
                        HorizontalDivider(color = ext.glassBorder.copy(alpha = 0.35f), modifier = Modifier.padding(vertical = 8.dp))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(Color(cat.colorHex))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cat.label, style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                            Text(cat.detail, style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                        }
                        Text(
                            text = StorageCalculator.formatByteSize(cat.bytes),
                            style = MonoNumericStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                            color = ext.textPrimary
                        )
                    }
                }
            }
        }

        // Refresh & Scoped Clear Cache Actions
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onRefresh,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("storage_refresh_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Refresh")
                }
                Button(
                    onClick = { showClearConfirm = true },
                    enabled = breakdown.exportCacheBytes > 0L || breakdown.exportCacheFileCount > 0,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.accentContainer, contentColor = Color.White),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("storage_clear_cache_button")
                ) {
                    Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Clear Cache")
                }
            }
        }

        item {
            SettingsInfoBanner(
                tint = StatusPresent,
                text = "Clear Cache removes ONLY temporary exported PDF/CSV/JSON share files inside cache/exports/. " +
                    "Students, attendance sessions, timetable, profile, saved photo, and backup history are never deleted."
            )
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear Export Cache?") },
            text = {
                Text(
                    "This deletes ${breakdown.exportCacheFileCount} temporary file(s) (${StorageCalculator.formatByteSize(breakdown.exportCacheBytes)}) " +
                        "from the temporary exports cache.\n\nYour student roster, attendance records, profile photo, and backup history will NOT be touched."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirm = false
                        onClearExportCache()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.accentContainer, contentColor = Color.White)
                ) { Text("Clear Cache") }
            },
            dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun MiniStatBadge(label: String, value: String, modifier: Modifier = Modifier) {
    val ext = LocalAttendXColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(ext.backgroundBottom.copy(alpha = 0.55f))
            .border(1.dp, ext.glassBorder.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .padding(vertical = 8.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, style = MonoNumericStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold), color = ext.textPrimary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = ext.textSecondary)
    }
}
