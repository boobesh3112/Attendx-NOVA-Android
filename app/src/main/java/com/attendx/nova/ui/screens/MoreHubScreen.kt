package com.attendx.nova.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.attendx.nova.data.AttendanceAnalytics
import com.attendx.nova.model.SecondaryRoute
import com.attendx.nova.ui.components.GlassCard
import com.attendx.nova.ui.components.StatusPill
import com.attendx.nova.ui.theme.AnimationMode
import com.attendx.nova.ui.theme.LocalAnimationMode
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.StatusLeave
import com.attendx.nova.ui.theme.StatusOnDuty
import com.attendx.nova.ui.theme.StatusPresent
import com.attendx.nova.viewmodel.AttendXUiState

/**
 * Dedicated "More" destination in the 5-tab floating bottom dock.
 * Surfaces Students, Faculty, and Reports prominently (keeping More highlighted while viewing them),
 * plus quick utilities for Attendance Calendar, Holidays, and Export Center.
 */
@Composable
fun MoreHubScreen(
    state: AttendXUiState,
    onOpenSecondary: (SecondaryRoute) -> Unit,
    contentPadding: PaddingValues
) {
    val ext = LocalAttendXColors.current
    val animMode = LocalAnimationMode.current
    val loggedDays = remember(state.sessions) {
        AttendanceAnalytics.computeDaySeries(state.sessions).size
    }
    var visible by remember { mutableStateOf(animMode == AnimationMode.OFF) }
    LaunchedEffect(Unit) { visible = true }

    LazyColumn(
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("more_hub_screen")
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "More",
                    style = MaterialTheme.typography.headlineLarge,
                    color = ext.textPrimary
                )
                Text(
                    text = "Directories, analytics & planning tools",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textSecondary
                )
            }
        }

        item {
            AnimatedVisibility(
                visible = visible,
                enter = if (animMode == AnimationMode.OFF) fadeIn(tween(0))
                else fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 6 }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "CORE WORKSPACE",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = ext.accent
                    )
                    MoreDestinationCard(
                        icon = Icons.Rounded.People,
                        accent = ext.accent,
                        title = "Students",
                        subtitle = "Roster, profiles, QR & Code 128 passes",
                        badgeText = "${state.students.size} students",
                        testTag = "more_open_students",
                        onClick = { onOpenSecondary(SecondaryRoute.STUDENTS) }
                    )
                    MoreDestinationCard(
                        icon = Icons.Rounded.School,
                        accent = StatusOnDuty,
                        title = "Faculty",
                        subtitle = "Teaching staff, departments & contact actions",
                        badgeText = "${state.faculty.size} staff",
                        testTag = "more_open_faculty",
                        onClick = { onOpenSecondary(SecondaryRoute.FACULTY) }
                    )
                    MoreDestinationCard(
                        icon = Icons.Rounded.BarChart,
                        accent = StatusPresent,
                        title = "Reports & Analytics",
                        subtitle = "Trends, low-attendance alerts & faculty chart",
                        badgeText = if (loggedDays > 0) "$loggedDays days" else "Ready",
                        testTag = "more_open_reports",
                        onClick = { onOpenSecondary(SecondaryRoute.REPORTS) }
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "UTILITIES",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = ext.textSecondary
                )
                MoreDestinationCard(
                    icon = Icons.Rounded.CalendarMonth,
                    accent = ext.accent,
                    title = "Attendance Calendar",
                    subtitle = "Inspect day-by-day history and jump to Mark",
                    badgeText = null,
                    testTag = "more_open_calendar",
                    onClick = { onOpenSecondary(SecondaryRoute.CALENDAR) }
                )
                MoreDestinationCard(
                    icon = Icons.Rounded.Event,
                    accent = StatusLeave,
                    title = "Holiday Calendar",
                    subtitle = "Manage campus and public holidays",
                    badgeText = "${state.holidays.size}",
                    testTag = "more_open_holidays",
                    onClick = { onOpenSecondary(SecondaryRoute.HOLIDAYS) }
                )
                MoreDestinationCard(
                    icon = Icons.Rounded.Download,
                    accent = StatusPresent,
                    title = "Export Center",
                    subtitle = "Generate PDF, CSV, Markdown, JSON & TXT",
                    badgeText = null,
                    testTag = "more_open_export",
                    onClick = { onOpenSecondary(SecondaryRoute.EXPORT) }
                )
            }
        }
    }
}

@Composable
private fun MoreDestinationCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    badgeText: String?,
    testTag: String,
    onClick: () -> Unit
) {
    val ext = LocalAttendXColors.current
    GlassCard(
        contentPadding = PaddingValues(14.dp),
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .semantics { contentDescription = "$title. $subtitle" }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = ext.textPrimary
                    )
                    if (!badgeText.isNullOrBlank()) {
                        StatusPill(text = badgeText, color = accent)
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textSecondary
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = ext.textSecondary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
