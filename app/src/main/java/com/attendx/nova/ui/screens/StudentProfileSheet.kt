package com.attendx.nova.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.R
import com.attendx.nova.data.StudentCodeEncoder
import com.attendx.nova.model.ClassProfile
import com.attendx.nova.model.Student
import com.attendx.nova.model.StudentAttendanceStat
import com.attendx.nova.ui.components.GlassCard
import com.attendx.nova.ui.components.PrimaryPillButton
import com.attendx.nova.ui.components.StatusPill
import com.attendx.nova.ui.components.VisualBarcodeCard
import com.attendx.nova.ui.components.FeedbackSeverity
import com.attendx.nova.ui.components.VisualQrCard
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.MonoNumericStyle
import com.attendx.nova.ui.theme.StatusAbsent
import com.attendx.nova.ui.theme.StatusLeave
import com.attendx.nova.ui.theme.StatusOnDuty
import com.attendx.nova.ui.theme.StatusPresent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentProfileModalSheet(
    student: Student,
    stat: StudentAttendanceStat?,
    profile: ClassProfile,
    thresholdPercent: Int,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEdit: () -> Unit,
    onRequestDelete: () -> Unit,
    onFeedback: (String, FeedbackSeverity) -> Unit = { _, _ -> }
) {
    val ext = LocalAttendXColors.current
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Details, 1=QR, 2=Barcode

    val pct = stat?.percentage
    val ringColor = when {
        pct == null -> ext.accent
        pct >= 90f -> StatusPresent
        pct >= thresholdPercent -> ext.accent
        else -> StatusAbsent
    }
    val idSummary = listOf(student.rollNumber, student.registerNumber).filter { it.isNotBlank() }.joinToString(" • ")

    fun copyToClipboard(label: String, value: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, value))
        onFeedback("$label copied", FeedbackSeverity.SUCCESS)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ext.glassSurfaceElevated,
        scrimColor = Color.Black.copy(alpha = 0.6f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Utility Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close profile", tint = ext.textPrimary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            if (student.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = stringResource(R.string.cd_favorite),
                            tint = if (student.isFavorite) StatusLeave else ext.textSecondary
                        )
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit student", tint = ext.accent)
                    }
                    IconButton(onClick = onRequestDelete) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete student", tint = StatusAbsent)
                    }
                }
            }

            // Identity Header with Attendance Ring
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(modifier = Modifier.size(66.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stroke = 6f
                        drawArc(
                            color = ext.subtleFill,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(stroke, cap = StrokeCap.Round)
                        )
                        val sweep = ((pct ?: 0f) / 100f) * 360f
                        drawArc(
                            color = ringColor,
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            style = Stroke(stroke, cap = StrokeCap.Round)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(ext.accentContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            student.name.firstOrNull()?.uppercase() ?: "?",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        student.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = ext.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            idSummary.ifBlank { "No ID" },
                            style = MonoNumericStyle.copy(fontSize = 12.sp),
                            color = ext.textSecondary,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (idSummary.isNotBlank()) {
                            IconButton(onClick = { copyToClipboard("Student ID", idSummary) }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy ID", tint = ext.accent, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill(
                            text = if (pct == null) "No logs" else "${pct.toInt()}% • ${stat.attended}/${stat.totalMarked}",
                            color = ringColor
                        )
                        StatusPill(text = student.accommodation, color = ext.accent)
                    }
                }
            }

            // Quick Contact Bar
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickContactTile("Call", Icons.Rounded.Call, StatusPresent, student.phone.isNotBlank(), Modifier.weight(1f)) {
                    runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${student.phone}"))) }
                        .onFailure { onFeedback("No phone app found", FeedbackSeverity.WARNING) }
                }
                QuickContactTile("WhatsApp", Icons.Rounded.Chat, StatusPresent, student.phone.isNotBlank(), Modifier.weight(1f)) {
                    val digits = student.phone.filter { it.isDigit() }
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits"))) }
                        .onFailure { onFeedback("No browser or WhatsApp available", FeedbackSeverity.WARNING) }
                }
                QuickContactTile("Email", Icons.Rounded.Email, StatusOnDuty, student.email.isNotBlank(), Modifier.weight(1f)) {
                    runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${student.email}"))) }
                        .onFailure { onFeedback("No email app found", FeedbackSeverity.WARNING) }
                }
                QuickContactTile("Share", Icons.Rounded.Share, ext.accent, true, Modifier.weight(1f)) {
                    val shareText = buildString {
                        appendLine("Student Profile — AttendX Nova")
                        appendLine("Name: ${student.name}")
                        appendLine("Roll: ${student.rollNumber}")
                        if (student.registerNumber.isNotBlank()) appendLine("Reg No: ${student.registerNumber}")
                        if (pct != null && stat != null) appendLine("Attendance: %.1f%% (${stat.attended}/${stat.totalMarked})".format(pct))
                        if (profile.classLabel.isNotBlank()) appendLine("Class: ${profile.classLabel}")
                    }
                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }, "Share Student Profile"))
                }
            }

            // Segmented Tabs: Details | QR Code | Barcode
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(ext.subtleFill)
                    .border(1.dp, ext.glassBorder, RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("Details", "QR Code", "Barcode").forEachIndexed { idx, label ->
                    val selected = selectedTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) ext.accentContainer else Color.Transparent)
                            .clickable { selectedTab = idx },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) Color.White else ext.textSecondary
                        )
                    }
                }
            }

            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                label = "student_profile_tab"
            ) { tab ->
                when (tab) {
                    0 -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (stat != null && stat.totalMarked > 0) {
                                GlassCard(contentPadding = PaddingValues(14.dp)) {
                                    Text("Attendance Breakdown", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                                    Spacer(Modifier.height(8.dp))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        StatChip("P", stat.presentSessions, StatusPresent)
                                        StatChip("OD", stat.onDutySessions, StatusOnDuty)
                                        StatChip("A", stat.absentSessions, StatusAbsent)
                                        StatChip("L", stat.leaveSessions, StatusLeave)
                                        StatChip("O", stat.otherSessions, ext.accent)
                                    }
                                    val needed = stat.classesNeededFor(thresholdPercent)
                                    if (needed > 0) {
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            "Needs $needed consecutive class(es) to reach $thresholdPercent%.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = StatusLeave
                                        )
                                    }
                                }
                            }

                            GlassCard(contentPadding = PaddingValues(14.dp)) {
                                ProfileDetailRow("Phone", student.phone.ifBlank { "Not added" })
                                HorizontalDivider(color = ext.glassBorder.copy(alpha = 0.4f), modifier = Modifier.padding(vertical = 8.dp))
                                ProfileDetailRow("Email", student.email.ifBlank { "Not added" })
                                HorizontalDivider(color = ext.glassBorder.copy(alpha = 0.4f), modifier = Modifier.padding(vertical = 8.dp))
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        ProfileDetailRow("Gender", student.gender)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        ProfileDetailRow("Semester", student.semester.ifBlank { profile.semester })
                                    }
                                }
                                HorizontalDivider(color = ext.glassBorder.copy(alpha = 0.4f), modifier = Modifier.padding(vertical = 8.dp))
                                ProfileDetailRow("Class & Institution", listOf(profile.classLabel, profile.institution).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "Not set" })
                            }
                        }
                    }

                    1 -> {
                        val qrPayload = remember(student) { StudentCodeEncoder.buildMinimalQrPayload(student) }
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            VisualQrCard(
                                payload = qrPayload,
                                caption = idSummary.ifBlank { qrPayload.ifBlank { "UNASSIGNED" } }
                            )
                            Text(
                                "Standards-compliant QR Code (ISO/IEC 18004, UTF-8, ECC-M, 4-module quiet zone). Encodes minimal ID only — no phone, email, or name.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textSecondary
                            )
                            PrimaryPillButton(
                                text = "Copy ID Payload",
                                icon = Icons.Rounded.ContentCopy,
                                onClick = { copyToClipboard("Student QR Payload", qrPayload) },
                                enabled = qrPayload.isNotBlank(),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    else -> {
                        val barcodePayload = remember(student) { StudentCodeEncoder.buildBarcodePayload(student) }
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            VisualBarcodeCard(
                                code = barcodePayload
                            )
                            Text(
                                "Standards-compliant Code 128 barcode (printable ASCII with quiet zone). Device camera scanning requires physical verification.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.textSecondary
                            )
                            PrimaryPillButton(
                                text = "Copy Number",
                                icon = Icons.Rounded.ContentCopy,
                                onClick = { copyToClipboard("Reg/Roll Number", barcodePayload) },
                                enabled = barcodePayload.isNotBlank(),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickContactTile(
    label: String,
    icon: ImageVector,
    tint: Color,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val ext = LocalAttendXColors.current
    Column(
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(ext.subtleFill)
            .border(1.dp, ext.glassBorder, RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = if (enabled) tint else ext.textSecondary.copy(alpha = 0.45f), modifier = Modifier.size(18.dp))
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) ext.textPrimary else ext.textSecondary.copy(alpha = 0.45f)
        )
    }
}

@Composable
private fun ProfileDetailRow(label: String, value: String) {
    val ext = LocalAttendXColors.current
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = ext.textSecondary)
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = ext.textPrimary)
    }
}

@Composable
private fun StatChip(code: String, count: Int, color: Color) {
    val ext = LocalAttendXColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(count.toString(), style = MonoNumericStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold), color = color)
        Text(code, style = MaterialTheme.typography.labelSmall, color = ext.textSecondary)
    }
}
