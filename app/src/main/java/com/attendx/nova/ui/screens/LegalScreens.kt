package com.attendx.nova.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.R
import com.attendx.nova.ui.components.GlassCard
import com.attendx.nova.ui.components.PrimaryPillButton
import com.attendx.nova.ui.components.StatusPill
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.MonoNumericStyle
import com.attendx.nova.ui.theme.StatusPresent

@Composable
fun PrivacyPolicyScreen(
    onBack: () -> Unit,
    onOpenTerms: () -> Unit,
    contentPadding: PaddingValues
) {
    LegalDocumentScreen(
        title = "Privacy Policy",
        subtitle = "AttendX Nova • Local-First Data",
        badge = "On-Device Storage",
        badgeColor = StatusPresent,
        summary = "AttendX Nova is built around on-device storage. Your class rosters, faculty contacts, timetables, and attendance records remain on your Android device unless you choose to export or share them.",
        sections = listOf(
            "1. Data Stored on Your Device" to "The app stores only the academic details you enter: your profile name, college/class metadata, student names and roll numbers, faculty directory entries, timetable periods, holiday dates, and daily attendance statuses.",
            "2. How Attendance Data Is Used" to "Your stored data is used solely to render dashboards, calculate percentages, highlight low-attendance thresholds, and export reports in PDF, CSV, Markdown, JSON, or TXT.",
            "3. Security & Biometric Prompts" to "When biometric unlock is enabled in future builds, AttendX Nova delegates verification to the Android system biometric prompt. Fingerprint or face templates are never accessed or stored by the application.",
            "4. Exports, Backups & Sharing" to "Files generated in the Export Center or Backup screen are saved locally or passed to the Android Share Sheet only when you tap Save or Share. Review recipients carefully before sharing student attendance records.",
            "5. Data Deletion & Semester Reset" to "You can remove individual students, faculty entries, or holidays at any time, or clear semester records using the End Semester tool. Uninstalling AttendX Nova removes app-private local data from your device."
        ),
        crossLinkLabel = "Terms",
        crossLinkIcon = Icons.Rounded.Gavel,
        onCrossLink = onOpenTerms,
        onBack = onBack,
        contentPadding = contentPadding
    )
}

@Composable
fun TermsConditionsScreen(
    onBack: () -> Unit,
    onOpenPrivacy: () -> Unit,
    contentPadding: PaddingValues
) {
    val ext = LocalAttendXColors.current
    LegalDocumentScreen(
        title = "Terms & Conditions",
        subtitle = "AttendX Nova • v1.0.0",
        badge = "Legal Agreement",
        badgeColor = ext.accent,
        summary = "These Terms & Conditions govern your use of the AttendX Nova Android application for class attendance tracking, timetable management, and academic reporting.",
        sections = listOf(
            "1. Acceptance of Terms" to "By installing, opening, or using AttendX Nova, you agree to these Terms & Conditions. If you do not agree with any part of these terms, please discontinue use of the application and remove it from your device.",
            "2. Authorized Academic Use" to "AttendX Nova is designed for Class Representatives, faculty coordinators, and students to record and review class attendance. You are responsible for ensuring that roster details, roll numbers, and attendance entries are accurate and authorized by your institution.",
            "3. Local-First Records & Backups" to "Attendance logs, timetables, student lists, and faculty directories are stored locally on your device. You are responsible for creating periodic backups via the Backup or Export Center before uninstalling the app, clearing device storage, or ending a semester.",
            "4. Security & Access Controls" to "Keep your device screen lock and exported reports secure. Do not share backups or attendance sheets with unauthorized recipients.",
            "5. End-of-Semester Archiving" to "Using the End Semester workflow clears active semester attendance records as described in the confirmation prompt. Once confirmed, deleted records cannot be recovered unless you previously saved a portable backup file.",
            "6. Limitation of Liability" to "AttendX Nova is provided on an \"as-is\" basis without warranties of uninterrupted availability. Always verify official institutional attendance submissions against your exported reports."
        ),
        crossLinkLabel = "Privacy Policy",
        crossLinkIcon = Icons.Rounded.PrivacyTip,
        onCrossLink = onOpenPrivacy,
        onBack = onBack,
        contentPadding = contentPadding
    )
}

@Composable
private fun LegalDocumentScreen(
    title: String,
    subtitle: String,
    badge: String,
    badgeColor: androidx.compose.ui.graphics.Color,
    summary: String,
    sections: List<Pair<String, String>>,
    crossLinkLabel: String,
    crossLinkIcon: androidx.compose.ui.graphics.vector.ImageVector,
    onCrossLink: () -> Unit,
    onBack: () -> Unit,
    contentPadding: PaddingValues
) {
    val ext = LocalAttendXColors.current
    val scrollState = rememberScrollState()
    val progress = if (scrollState.maxValue == 0) 1f else (scrollState.value.toFloat() / scrollState.maxValue.toFloat()).coerceIn(0f, 1f)
    val readPct = (progress * 100).toInt().coerceAtLeast(15)

    Column(modifier = Modifier.fillMaxWidth()) {
        // Sticky header + reading progress bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = ext.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.headlineMedium, color = ext.textPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
            }
            Text(
                "$readPct%",
                style = MonoNumericStyle.copy(fontSize = 12.sp),
                color = ext.accent,
                modifier = Modifier.padding(end = 12.dp)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(ext.subtleFill)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(readPct / 100f)
                    .height(3.dp)
                    .background(ext.accent)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Spacer(Modifier.height(4.dp))
            GlassCard {
                StatusPill(text = badge, color = badgeColor)
                Spacer(Modifier.height(10.dp))
                Text(summary, style = MaterialTheme.typography.bodyMedium, color = ext.textPrimary)
            }

            GlassCard {
                sections.forEachIndexed { idx, (heading, body) ->
                    if (idx > 0) {
                        HorizontalDivider(color = ext.glassBorder.copy(alpha = 0.45f), modifier = Modifier.padding(vertical = 12.dp))
                    }
                    Text(heading, style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(body, style = MaterialTheme.typography.bodyMedium, color = ext.textSecondary)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onCrossLink,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(crossLinkIcon, contentDescription = null, modifier = Modifier.padding(end = 6.dp))
                    Text(crossLinkLabel)
                }
                PrimaryPillButton(
                    text = "Done",
                    onClick = onBack,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
