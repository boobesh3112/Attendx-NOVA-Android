package com.attendx.nova.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.R
import com.attendx.nova.data.AttendanceAnalytics
import com.attendx.nova.data.ReportExporter
import com.attendx.nova.model.ExportFormat
import com.attendx.nova.model.ExportScope
import com.attendx.nova.ui.components.GlassCard
import com.attendx.nova.ui.components.PrimaryPillButton
import com.attendx.nova.ui.components.StatusPill
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.MonoNumericStyle
import com.attendx.nova.ui.theme.StatusAbsent
import com.attendx.nova.ui.theme.StatusPresent
import com.attendx.nova.viewmodel.AttendXUiState

@Composable
fun ExportCenterScreen(
    state: AttendXUiState,
    onBack: () -> Unit,
    onCopy: (ExportFormat, ExportScope, String) -> Unit,
    onShare: (ExportFormat, ExportScope, String) -> Unit,
    contentPadding: PaddingValues
) {
    val ext = LocalAttendXColors.current
    var format by remember { mutableStateOf(ExportFormat.PDF) }
    var scope by remember { mutableStateOf(ExportScope.LAST_30_DAYS) }
    var note by remember { mutableStateOf("") }

    val filtered = remember(state.sessions, scope) {
        AttendanceAnalytics.filterSessionsByScope(state.sessions, scope)
    }
    val daySeries = remember(filtered) { AttendanceAnalytics.computeDaySeries(filtered) }
    val avg = remember(daySeries) { AttendanceAnalytics.computeOverallPercentage(daySeries) }
    val totalPresent = remember(daySeries) { daySeries.sumOf { it.attended } }
    val totalAbsent = remember(daySeries) { daySeries.sumOf { it.absent } }

    val previewText = remember(format, scope, state.profile, state.students, state.sessions, note) {
        ReportExporter.buildTextContent(
            if (format == ExportFormat.PDF) ExportFormat.TXT else format,
            scope, state.profile, state.students, state.sessions, note
        ).lines().take(12).joinToString("\n")
    }

    LazyColumn(
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = ext.textPrimary)
                }
                Column {
                    Text("Export Center", style = MaterialTheme.typography.headlineLarge, color = ext.textPrimary)
                    Text("${state.profile.classLabel} • Real file export & share", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                }
            }
        }

        // Format Picker
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Export Format", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                    StatusPill(text = format.ext.uppercase(), color = ext.accent)
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExportFormat.entries.forEach { f ->
                        val selected = f == format
                        val icon = when (f) {
                            ExportFormat.PDF -> Icons.Rounded.PictureAsPdf
                            ExportFormat.CSV -> Icons.Rounded.TableChart
                            ExportFormat.JSON -> Icons.Rounded.Code
                            else -> Icons.Rounded.Description
                        }
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) ext.accentContainer else ext.subtleFill)
                                .border(1.dp, if (selected) ext.accent else ext.glassBorder, RoundedCornerShape(14.dp))
                                .clickable { format = f }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(icon, contentDescription = null, tint = if (selected) Color.White else ext.textPrimary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.height(4.dp))
                            Text(f.label, style = MaterialTheme.typography.labelSmall, color = if (selected) Color.White else ext.textPrimary)
                        }
                    }
                }
            }
        }

        // Scope Picker
        item {
            GlassCard {
                Text("Duration", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExportScope.entries.forEach { s ->
                        FilterChip(
                            selected = scope == s,
                            onClick = { scope = s },
                            label = { Text(s.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ext.accentContainer,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Optional remark / faculty note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Live Preview
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Live Export Preview", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                    Text("${format.label} • ${scope.label}", style = MaterialTheme.typography.bodySmall, color = ext.accent)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    PreviewKpi("Avg", avg?.let { "%.1f%%".format(it) } ?: "—", ext.accent, Modifier.weight(1f))
                    PreviewKpi("Present", "$totalPresent", StatusPresent, Modifier.weight(1f))
                    PreviewKpi("Absent", "$totalAbsent", StatusAbsent, Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = previewText,
                    style = MonoNumericStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Normal),
                    color = ext.textSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ext.subtleFill)
                        .padding(10.dp)
                )
            }
        }

        // Actions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryPillButton(
                    text = "Export & Share ${format.label}",
                    icon = Icons.Rounded.Share,
                    onClick = { onShare(format, scope, note) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_share_button")
                )
                PrimaryPillButton(
                    text = "Copy Text to Clipboard",
                    icon = Icons.Rounded.ContentCopy,
                    containerColor = ext.subtleFill,
                    contentColor = ext.textPrimary,
                    onClick = { onCopy(format, scope, note) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_copy_button")
                )
            }
        }
    }
}

@Composable
private fun PreviewKpi(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    val ext = LocalAttendXColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(ext.subtleFill)
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = ext.textSecondary)
        Text(value, style = MonoNumericStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold), color = color)
    }
}
