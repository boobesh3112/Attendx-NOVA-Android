package com.attendx.nova.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.model.AuthSession
import com.attendx.nova.model.LocalDataSummary
import com.attendx.nova.ui.components.GlassCard
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.MonoNumericStyle
import com.attendx.nova.ui.theme.StatusPresent

/**
 * Confirmation gate shown when an authenticated user opens a device that already holds
 * local AttendX Nova data. Guarantees local records are never silently merged, overwritten,
 * deleted, or uploaded without explicit user confirmation.
 */
@Composable
fun LocalMigrationScreen(
    session: AuthSession,
    summary: LocalDataSummary,
    onKeepAndContinue: () -> Unit,
    onSwitchAccount: () -> Unit
) {
    val ext = LocalAttendXColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF421480), Color(0xFF2B0E54), Color(0xFF140826))
                )
            )
            .testTag("local_migration_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp)
                .widthIn(max = 460.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(StatusPresent.copy(alpha = 0.16f))
                    .border(1.5.dp, StatusPresent.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = StatusPresent,
                    modifier = Modifier.size(34.dp)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Existing Local Data Found",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "This device already has saved AttendX Nova records. Nothing will be erased, merged, or uploaded without your confirmation.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.textSecondary,
                    textAlign = TextAlign.Center
                )
            }

            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "WORKSPACE SUMMARY",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                        color = ext.accent
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SummaryTile(Icons.Rounded.Groups, "Students", summary.studentsCount, Modifier.weight(1f))
                        SummaryTile(Icons.Rounded.FactCheck, "Sessions", summary.sessionsCount, Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SummaryTile(Icons.Rounded.CalendarMonth, "Periods", summary.periodsCount, Modifier.weight(1f))
                        SummaryTile(Icons.Rounded.Person, "Faculty", summary.facultyCount, Modifier.weight(1f))
                    }
                }
            }

            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Active Session: ${session.mode.label}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = ext.textPrimary
                    )
                    Text(
                        text = if (session.isCloudAuthenticated) {
                            "Signed in as ${session.email.ifBlank { session.displayName }}. Continuing keeps your existing local records linked only on this device until you explicitly export or configure cloud sync."
                        } else {
                            "Continuing in Local-Only mode keeps all existing rosters, schedules, faculty, and attendance logs intact on this device."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary
                    )
                }
            }

            Button(
                onClick = onKeepAndContinue,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ext.accentContainer, contentColor = Color.White),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("migration_keep_continue_button")
            ) {
                Text("Keep Local Data & Continue", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
            }

            OutlinedButton(
                onClick = onSwitchAccount,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, ext.glassBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("migration_switch_account_button")
            ) {
                Text("Return to Sign In", color = ext.textPrimary)
            }
        }
    }
}

@Composable
private fun SummaryTile(
    icon: ImageVector,
    label: String,
    count: Int,
    modifier: Modifier = Modifier
) {
    val ext = LocalAttendXColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(ext.backgroundBottom.copy(alpha = 0.55f))
            .border(1.dp, ext.glassBorder.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = ext.accent, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = ext.textSecondary)
        }
        Text(
            text = count.toString(),
            style = MonoNumericStyle.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
            color = ext.textPrimary
        )
    }
}
