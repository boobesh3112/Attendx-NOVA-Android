package com.attendx.nova.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.MonoNumericStyle
import com.attendx.nova.ui.theme.StatusAbsent
import com.attendx.nova.ui.theme.StatusOnDuty
import com.attendx.nova.ui.theme.StatusPresent
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AttendanceDonutChart(
    present: Int,
    absent: Int,
    onDuty: Int,
    leave: Int = 0,
    size: Dp = 112.dp,
    modifier: Modifier = Modifier
) {
    val ext = LocalAttendXColors.current
    val total = (present + absent + onDuty + leave).coerceAtLeast(0)
    val rateText = if (total == 0) "—" else "${(((present + onDuty) * 100f) / total).toInt()}%"

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = this.size.minDimension * 0.14f
            val inset = strokeWidth / 2f
            val arcSize = Size(this.size.width - strokeWidth, this.size.height - strokeWidth)
            val topLeft = Offset(inset, inset)

            if (total == 0) {
                drawArc(
                    color = ext.subtleFill,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            } else {
                var startAngle = -90f
                val segments = listOf(
                    present to StatusPresent,
                    onDuty to StatusOnDuty,
                    absent to StatusAbsent,
                    leave to Color(0xFFF59E0B)
                )
                segments.forEach { (count, color) ->
                    if (count > 0) {
                        val sweep = (count.toFloat() / total.toFloat()) * 360f
                        drawArc(
                            color = color,
                            startAngle = startAngle,
                            sweepAngle = sweep.coerceAtLeast(2f),
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                        )
                        startAngle += sweep
                    }
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = rateText,
                style = MonoNumericStyle.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                color = ext.textPrimary
            )
            if (total > 0) {
                Text(
                    text = "${present + onDuty}/$total",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.textSecondary
                )
            }
        }
    }
}

@Composable
fun TrendLineChart(
    values: List<Float>,
    labels: List<String>,
    thresholdPercent: Float = 75f,
    modifier: Modifier = Modifier
) {
    val ext = LocalAttendXColors.current
    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            val leftPad = 12f
            val rightPad = 12f
            val topPad = 14f
            val bottomPad = 14f
            val chartW = size.width - leftPad - rightPad
            val chartH = size.height - topPad - bottomPad

            // 75% target dashed line
            val thresholdY = topPad + chartH * (1f - (thresholdPercent / 100f).coerceIn(0f, 1f))
            drawLine(
                color = Color(0xFFF59E0B).copy(alpha = 0.7f),
                start = Offset(leftPad, thresholdY),
                end = Offset(size.width - rightPad, thresholdY),
                strokeWidth = 2.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            )

            if (values.isEmpty()) return@Canvas

            val stepX = if (values.size == 1) 0f else chartW / (values.size - 1).toFloat()
            val pts = values.mapIndexed { idx, v ->
                val x = if (values.size == 1) size.width / 2f else leftPad + idx * stepX
                val y = topPad + chartH * (1f - (v / 100f).coerceIn(0f, 1f))
                Offset(x, y)
            }

            if (pts.size >= 2) {
                val fillPath = Path().apply {
                    moveTo(pts.first().x, topPad + chartH)
                    pts.forEach { lineTo(it.x, it.y) }
                    lineTo(pts.last().x, topPad + chartH)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(ext.accent.copy(alpha = 0.35f), Color.Transparent),
                        startY = topPad,
                        endY = topPad + chartH
                    )
                )
                val linePath = Path().apply {
                    moveTo(pts.first().x, pts.first().y)
                    for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                }
                drawPath(
                    path = linePath,
                    color = ext.accent,
                    style = Stroke(width = 5f, cap = StrokeCap.Round)
                )
            }

            pts.forEachIndexed { idx, p ->
                val color = if (values[idx] >= thresholdPercent) StatusPresent else StatusAbsent
                drawCircle(color = color, radius = 7f, center = p)
                drawCircle(color = ext.backgroundBottom, radius = 3.5f, center = p)
            }
        }
        if (labels.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val displayLabels = if (labels.size > 6) {
                    listOf(labels.first(), labels[labels.size / 3], labels[(labels.size * 2) / 3], labels.last())
                } else labels
                displayLabels.forEach { lbl ->
                    Text(
                        text = lbl,
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
fun WeekdayBarChart(
    items: List<Triple<String, Int, Int>>, // dayLabel, attended, absent
    modifier: Modifier = Modifier
) {
    val ext = LocalAttendXColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Bottom
    ) {
        items.forEach { (label, attended, absent) ->
            val total = attended + absent
            val pct = if (total == 0) 0f else (attended.toFloat() / total.toFloat())
            val pctText = if (total == 0) "—" else "${(pct * 100).toInt()}%"
            val pctColor = when {
                total == 0 -> ext.textSecondary
                pct >= 0.75f -> StatusPresent
                else -> StatusAbsent
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = pctText,
                    style = MonoNumericStyle.copy(fontSize = 11.sp),
                    color = pctColor
                )
                Spacer(Modifier.height(6.dp))
                Canvas(
                    modifier = Modifier
                        .width(24.dp)
                        .height(86.dp)
                ) {
                    val radius = CornerRadius(12f, 12f)
                    drawRoundRect(
                        color = ext.subtleFill,
                        size = size,
                        cornerRadius = radius
                    )
                    if (total > 0) {
                        val absentH = size.height * (absent.toFloat() / total.toFloat())
                        val attendedH = size.height * pct
                        drawRoundRect(
                            color = StatusAbsent.copy(alpha = 0.85f),
                            topLeft = Offset(0f, 0f),
                            size = Size(size.width, size.height),
                            cornerRadius = radius
                        )
                        drawRoundRect(
                            color = StatusPresent,
                            topLeft = Offset(0f, absentH.coerceAtMost(size.height)),
                            size = Size(size.width, attendedH.coerceAtLeast(0f)),
                            cornerRadius = radius
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.textSecondary
                )
            }
        }
    }
}

@Composable
fun ClassRadarChart(
    axes: List<Pair<String, Float>>, // label, 0..1 score
    modifier: Modifier = Modifier
) {
    val ext = LocalAttendXColors.current
    if (axes.size < 3) return
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(164.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension * 0.42f
            val count = axes.size

            // Web rings
            listOf(0.33f, 0.66f, 1f).forEach { scale ->
                val ring = Path().apply {
                    for (i in 0 until count) {
                        val angle = -PI / 2 + (2 * PI * i) / count
                        val x = center.x + (radius * scale * cos(angle)).toFloat()
                        val y = center.y + (radius * scale * sin(angle)).toFloat()
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                }
                drawPath(ring, color = ext.glassBorder.copy(alpha = 0.55f), style = Stroke(width = 1.5f))
            }

            // Spokes
            for (i in 0 until count) {
                val angle = -PI / 2 + (2 * PI * i) / count
                val end = Offset(
                    center.x + (radius * cos(angle)).toFloat(),
                    center.y + (radius * sin(angle)).toFloat()
                )
                drawLine(ext.glassBorder.copy(alpha = 0.4f), center, end, strokeWidth = 1.2f)
            }

            // Value polygon
            val dataPath = Path().apply {
                axes.forEachIndexed { i, (_, score) ->
                    val clamped = score.coerceIn(0.08f, 1f)
                    val angle = -PI / 2 + (2 * PI * i) / count
                    val x = center.x + (radius * clamped * cos(angle)).toFloat()
                    val y = center.y + (radius * clamped * sin(angle)).toFloat()
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }
            drawPath(dataPath, color = ext.accent.copy(alpha = 0.32f))
            drawPath(dataPath, color = ext.accent, style = Stroke(width = 3.5f))
        }
    }
}
