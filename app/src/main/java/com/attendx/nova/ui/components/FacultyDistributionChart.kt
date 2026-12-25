package com.attendx.nova.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PieChart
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.data.FacultyDistributionResult
import com.attendx.nova.data.PeriodPalette
import com.attendx.nova.ui.theme.AnimationMode
import com.attendx.nova.ui.theme.LocalAnimationMode
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.MonoNumericStyle
import com.attendx.nova.ui.theme.StatusLeave

/**
 * Accessible Faculty Distribution pie/donut chart powered by [FacultyDistributionCalculator].
 * Always shows an honest empty state when no faculty period assignments exist, honors reduced
 * motion, and uses indexed color swatches + readable legend for similar-color accessibility.
 */
@Composable
fun FacultyDistributionPieChartCard(
    result: FacultyDistributionResult,
    modifier: Modifier = Modifier
) {
    val ext = LocalAttendXColors.current
    val context = LocalContext.current
    val appAnimMode = LocalAnimationMode.current
    val systemAnimScale = remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        } catch (_: Exception) {
            1f
        }
    }
    val effectiveAnimMode = if (systemAnimScale <= 0f) AnimationMode.OFF else appAnimMode

    var selectedKey by remember(result.slices) { mutableStateOf<String?>(null) }
    val selectedSlice = result.slices.firstOrNull { it.key == selectedKey }

    val sweepProgress = remember { Animatable(if (effectiveAnimMode == AnimationMode.OFF) 1f else 0f) }
    LaunchedEffect(result.totalAssignedPeriods, effectiveAnimMode) {
        if (effectiveAnimMode == AnimationMode.OFF) {
            sweepProgress.snapTo(1f)
        } else {
            sweepProgress.snapTo(0f)
            sweepProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 620, easing = FastOutSlowInEasing)
            )
        }
    }

    val accessibilitySummary = remember(result) {
        if (result.slices.isEmpty()) {
            "Faculty distribution chart. No faculty data available."
        } else {
            val parts = result.slices.joinToString(", ") {
                "${it.facultyName}: ${it.periodCount} periods (${it.roundedPercent}%)"
            }
            "Faculty distribution by ${result.measureLabel.lowercase()}. Total ${result.totalAssignedPeriods} assigned periods. $parts."
        }
    }

    GlassCard(
        contentPadding = PaddingValues(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("faculty_distribution_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Faculty Distribution",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = ext.textPrimary
                )
                Text(
                    text = result.measureLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textSecondary
                )
            }
            if (result.totalAssignedPeriods > 0) {
                StatusPill(
                    text = "${result.totalAssignedPeriods} slots",
                    color = ext.accent
                )
            }
        }

        if (result.unassignedPeriodCount > 0) {
            Spacer(Modifier.height(6.dp))
            StatusPill(
                text = "${result.unassignedPeriodCount} unassigned period(s) excluded",
                color = StatusLeave
            )
        }

        Spacer(Modifier.height(14.dp))

        if (result.slices.isEmpty() || result.totalAssignedPeriods == 0) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(ext.subtleFill)
                    .padding(horizontal = 18.dp, vertical = 22.dp)
                    .testTag("faculty_distribution_empty"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PieChart,
                    contentDescription = null,
                    tint = ext.textSecondary,
                    modifier = Modifier.size(34.dp)
                )
                Text(
                    text = "No faculty data available",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = ext.textPrimary
                )
                Text(
                    text = "Assign faculty members to timetable periods in Schedule to populate this chart.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textSecondary
                )
            }
        } else {
            // Centered Pie / Donut Chart
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(182.dp)
                        .semantics { contentDescription = accessibilitySummary },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeW = size.minDimension * 0.22f
                        val inset = strokeW / 2f + 4f
                        val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                        val topLeft = Offset(inset, inset)
                        val totalSweep = 360f * sweepProgress.value

                        // Track ring
                        drawArc(
                            color = ext.subtleFill,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeW)
                        )

                        var startAngle = -90f
                        val gapAngle = if (result.slices.size == 1) 0f else 2.2f
                        result.slices.forEach { slice ->
                            val rawSweep = (slice.periodCount.toFloat() / result.totalAssignedPeriods.toFloat()) * totalSweep
                            val drawSweep = (rawSweep - gapAngle).coerceAtLeast(if (rawSweep > 0f) 1.5f else 0f)
                            val sliceColor = Color(PeriodPalette.toArgbLong(slice.colorHex))
                            val isSelected = slice.key == selectedKey
                            val alpha = if (selectedKey == null || isSelected) 1f else 0.35f
                            val widthBoost = if (isSelected) strokeW + 8f else strokeW

                            drawArc(
                                color = sliceColor.copy(alpha = alpha),
                                startAngle = startAngle,
                                sweepAngle = drawSweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = widthBoost, cap = StrokeCap.Butt)
                            )
                            startAngle += rawSweep
                        }
                    }

                    // Center Readout
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 32.dp)
                    ) {
                        if (selectedSlice != null) {
                            Text(
                                text = "${selectedSlice.roundedPercent}%",
                                style = MonoNumericStyle.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                                color = Color(PeriodPalette.toArgbLong(selectedSlice.colorHex))
                            )
                            Text(
                                text = selectedSlice.facultyName,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = ext.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${selectedSlice.periodCount} period(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.textSecondary
                            )
                        } else {
                            Text(
                                text = "${result.totalAssignedPeriods}",
                                style = MonoNumericStyle.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold),
                                color = ext.textPrimary
                            )
                            Text(
                                text = "${result.slices.size} faculty",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.textSecondary
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Accessible, color-blind friendly indexed legend
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                result.slices.forEachIndexed { idx, slice ->
                    val swatchColor = Color(PeriodPalette.toArgbLong(slice.colorHex))
                    val isSelected = slice.key == selectedKey
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) swatchColor.copy(alpha = 0.14f) else ext.subtleFill)
                            .border(
                                1.dp,
                                if (isSelected) swatchColor.copy(alpha = 0.55f) else ext.glassBorder.copy(alpha = 0.45f),
                                RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                selectedKey = if (isSelected) null else slice.key
                            }
                            .padding(horizontal = 10.dp)
                            .testTag("faculty_slice_${idx + 1}")
                            .semantics {
                                contentDescription = "${idx + 1}. ${slice.facultyName}, ${slice.periodCount} periods, ${slice.roundedPercent} percent"
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(swatchColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${idx + 1}",
                                style = MonoNumericStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = slice.facultyName,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = ext.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = slice.secondaryLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = ext.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${slice.roundedPercent}%",
                                style = MonoNumericStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                color = swatchColor
                            )
                            Text(
                                text = "${slice.periodCount} slot${if (slice.periodCount == 1) "" else "s"}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = ext.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
