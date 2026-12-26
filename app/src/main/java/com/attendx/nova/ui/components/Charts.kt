package com.attendx.nova.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.ui.theme.AccentPink
import com.attendx.nova.ui.theme.AnimationMode
import com.attendx.nova.ui.theme.LocalAnimationMode
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.MonoNumericStyle
import com.attendx.nova.ui.theme.StatusAbsent
import com.attendx.nova.ui.theme.StatusLeave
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
    val mode = MotionPolicy.resolveEffectiveMode(LocalAnimationMode.current, rememberSystemAnimatorScale())
    val fillDurationMs = MotionPolicy.chartFillDurationMs(mode)
    val total = (present + absent + onDuty + leave).coerceAtLeast(0)
    val pct = if (total == 0) null else ((present + onDuty) * 100f) / total

    val fillAnim = remember { Animatable(if (mode == AnimationMode.OFF) 1f else 0f) }
    LaunchedEffect(total > 0, mode) {
        if (mode == AnimationMode.OFF) {
            fillAnim.snapTo(1f)
        } else if (total > 0) {
            fillAnim.animateTo(1f, tween(fillDurationMs, easing = FastOutSlowInEasing))
        } else {
            fillAnim.snapTo(0f)
        }
    }

    val pFrac by animateFloatAsState(
        targetValue = if (total == 0) 0f else present.toFloat() / total,
        animationSpec = tween(fillDurationMs, easing = FastOutSlowInEasing),
        label = "donut_p"
    )
    val odFrac by animateFloatAsState(
        targetValue = if (total == 0) 0f else onDuty.toFloat() / total,
        animationSpec = tween(fillDurationMs, easing = FastOutSlowInEasing),
        label = "donut_od"
    )
    val aFrac by animateFloatAsState(
        targetValue = if (total == 0) 0f else absent.toFloat() / total,
        animationSpec = tween(fillDurationMs, easing = FastOutSlowInEasing),
        label = "donut_a"
    )
    val lFrac by animateFloatAsState(
        targetValue = if (total == 0) 0f else leave.toFloat() / total,
        animationSpec = tween(fillDurationMs, easing = FastOutSlowInEasing),
        label = "donut_l"
    )

    val a11yText = if (total == 0) {
        "Attendance donut chart. No records yet."
    } else {
        "Attendance ${pct?.toInt()} percent. Present $present, On Duty $onDuty, Absent $absent, Leave $leave out of $total."
    }

    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = a11yText },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = this.size.minDimension * 0.14f
            val inset = strokeWidth / 2f
            val arcSize = Size(this.size.width - strokeWidth, this.size.height - strokeWidth)
            val topLeft = Offset(inset, inset)
            val fill = fillAnim.value.coerceIn(0f, 1f)

            // Neutral base ring
            drawArc(
                color = ext.subtleFill,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            if (total > 0) {
                val sum = (pFrac + odFrac + aFrac + lFrac).coerceAtLeast(0.0001f)
                val totalSweep = 360f * fill
                var startAngle = -90f
                val segments = listOf(
                    pFrac / sum to StatusPresent,
                    odFrac / sum to StatusOnDuty,
                    aFrac / sum to StatusAbsent,
                    lFrac / sum to StatusLeave
                )
                segments.forEach { (frac, color) ->
                    if (frac > 0.001f) {
                        val sweep = frac * totalSweep
                        drawArc(
                            color = color,
                            startAngle = startAngle,
                            sweepAngle = sweep.coerceAtLeast(if (fill > 0.05f) 1.5f else 0f),
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                        )
                        startAngle += sweep
                    }
                }

                // Soft leading liquid edge glow only while sweeping
                if (mode != AnimationMode.OFF && fill in 0.03f..0.985f) {
                    val radius = arcSize.width / 2f
                    val center = Offset(this.size.width / 2f, this.size.height / 2f)
                    val wave = if (mode == AnimationMode.HIGH) sin(fill * PI * 4f).toFloat() * 2.5f else 0f
                    val leadRad = Math.toRadians((-90f + totalSweep).toDouble())
                    val edge = Offset(
                        center.x + ((radius + wave) * cos(leadRad)).toFloat(),
                        center.y + ((radius + wave) * sin(leadRad)).toFloat()
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.85f), AccentPink.copy(alpha = 0.45f), Color.Transparent),
                            center = edge,
                            radius = strokeWidth * 0.7f
                        ),
                        radius = strokeWidth * 0.7f,
                        center = edge
                    )
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AnimatedPercentageText(
                targetPercent = pct,
                decimals = 0,
                emptyText = "—",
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
    val mode = MotionPolicy.resolveEffectiveMode(LocalAnimationMode.current, rememberSystemAnimatorScale())
    val drawDurationMs = MotionPolicy.chartFillDurationMs(mode)

    val drawProgress = remember { Animatable(if (mode == AnimationMode.OFF) 1f else 0f) }
    val signature = remember(values) { values.joinToString(",") { "%.1f".format(it) } }
    LaunchedEffect(signature, mode) {
        if (mode == AnimationMode.OFF || values.isEmpty()) {
            drawProgress.snapTo(1f)
        } else {
            drawProgress.snapTo(0f)
            drawProgress.animateTo(1f, tween(drawDurationMs, easing = FastOutSlowInEasing))
        }
    }

    val a11yText = remember(values, labels, thresholdPercent) {
        if (values.isEmpty()) {
            "Attendance trend chart. No trend data available."
        } else {
            val avg = values.average().toInt()
            "Attendance trend across ${values.size} sessions, average $avg percent, target ${thresholdPercent.toInt()} percent."
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = a11yText }
    ) {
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

            // Target dashed line
            val thresholdY = topPad + chartH * (1f - (thresholdPercent / 100f).coerceIn(0f, 1f))
            drawLine(
                color = StatusLeave.copy(alpha = 0.72f),
                start = Offset(leftPad, thresholdY),
                end = Offset(size.width - rightPad, thresholdY),
                strokeWidth = 2.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            )

            if (values.isEmpty()) return@Canvas

            val prog = drawProgress.value.coerceIn(0f, 1f)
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
                clipRect(right = leftPad + chartW * prog) {
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                ext.accent.copy(alpha = 0.36f),
                                AccentPink.copy(alpha = 0.14f),
                                Color.Transparent
                            ),
                            startY = topPad,
                            endY = topPad + chartH
                        )
                    )
                }

                val fullLinePath = Path().apply {
                    moveTo(pts.first().x, pts.first().y)
                    for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                }
                val partialLinePath = Path()
                val measure = PathMeasure()
                measure.setPath(fullLinePath, false)
                measure.getSegment(0f, measure.length * prog, partialLinePath, true)

                drawPath(
                    path = partialLinePath,
                    brush = Brush.horizontalGradient(
                        colors = listOf(ext.accent, AccentPink),
                        startX = leftPad,
                        endX = size.width - rightPad
                    ),
                    style = Stroke(width = 5f, cap = StrokeCap.Round)
                )
            }

            // Reveal points smoothly once the progressive line reaches them
            pts.forEachIndexed { idx, p ->
                val threshold = if (pts.size == 1) 0.1f else idx.toFloat() / (pts.size - 1).toFloat()
                val ptAlpha = ((prog - threshold * 0.85f) / 0.18f).coerceIn(0f, 1f)
                if (ptAlpha > 0.01f) {
                    val color = if (values[idx] >= thresholdPercent) StatusPresent else StatusAbsent
                    drawCircle(
                        color = color.copy(alpha = ptAlpha),
                        radius = 7f * (0.6f + 0.4f * ptAlpha),
                        center = p
                    )
                    drawCircle(
                        color = ext.backgroundBottom.copy(alpha = ptAlpha),
                        radius = 3.5f * (0.6f + 0.4f * ptAlpha),
                        center = p
                    )
                }
            }
        }
        if (labels.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            val labelAlpha = if (mode == AnimationMode.OFF) 1f else (drawProgress.value * 1.4f).coerceIn(0f, 1f)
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
                        color = ext.textSecondary.copy(alpha = labelAlpha)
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
    val mode = MotionPolicy.resolveEffectiveMode(LocalAnimationMode.current, rememberSystemAnimatorScale())
    val fillDurationMs = MotionPolicy.chartFillDurationMs(mode)

    val a11yText = remember(items) {
        if (items.isEmpty() || items.all { it.second + it.third == 0 }) {
            "Weekday attendance bar chart. No sessions recorded."
        } else {
            val summary = items.joinToString(", ") { (lbl, att, abs) ->
                val t = att + abs
                if (t == 0) "$lbl no data" else "$lbl ${((att * 100f) / t).toInt()} percent"
            }
            "Weekday attendance: $summary."
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = a11yText },
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Bottom
    ) {
        items.forEachIndexed { idx, (label, attended, absent) ->
            val total = attended + absent
            val pct = if (total == 0) 0f else (attended.toFloat() / total.toFloat())
            val animatedPct by animateFloatAsState(
                targetValue = pct,
                animationSpec = if (mode == AnimationMode.OFF) tween(0)
                else tween(
                    durationMillis = (fillDurationMs * 0.78f).toInt().coerceAtLeast(240),
                    delayMillis = MotionPolicy.barStaggerMs(idx, mode),
                    easing = FastOutSlowInEasing
                ),
                label = "weekday_bar_$idx"
            )
            val pctText = if (total == 0) "—" else "${(animatedPct * 100).toInt()}%"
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
                        val shownFill = (animatedPct / pct.coerceAtLeast(0.001f)).coerceIn(0f, 1f)
                        val totalBarH = size.height * shownFill
                        val topY = size.height - totalBarH
                        drawRoundRect(
                            color = StatusAbsent.copy(alpha = 0.78f),
                            topLeft = Offset(0f, topY),
                            size = Size(size.width, totalBarH),
                            cornerRadius = radius
                        )
                        val attendedH = size.height * animatedPct.coerceIn(0f, 1f)
                        if (attendedH > 1f) {
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(StatusPresent, StatusPresent.copy(alpha = 0.82f)),
                                    startY = size.height - attendedH,
                                    endY = size.height
                                ),
                                topLeft = Offset(0f, size.height - attendedH),
                                size = Size(size.width, attendedH),
                                cornerRadius = radius
                            )
                        }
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
    val mode = MotionPolicy.resolveEffectiveMode(LocalAnimationMode.current, rememberSystemAnimatorScale())
    val fillDurationMs = MotionPolicy.chartFillDurationMs(mode)
    if (axes.size < 3) return

    val animatedScores = axes.mapIndexed { idx, (_, score) ->
        animateFloatAsState(
            targetValue = score.coerceIn(0.08f, 1f),
            animationSpec = if (mode == AnimationMode.OFF) tween(0)
            else tween(
                durationMillis = fillDurationMs,
                delayMillis = MotionPolicy.barStaggerMs(idx, mode),
                easing = FastOutSlowInEasing
            ),
            label = "radar_axis_$idx"
        ).value
    }

    val a11yText = remember(axes) {
        val parts = axes.joinToString(", ") { (lbl, s) -> "$lbl ${(s * 100).toInt()} percent" }
        "Class performance radar chart: $parts."
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = a11yText },
        contentAlignment = Alignment.Center
    ) {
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

            // Animated value polygon
            val dataPath = Path().apply {
                animatedScores.forEachIndexed { i, clamped ->
                    val angle = -PI / 2 + (2 * PI * i) / count
                    val x = center.x + (radius * clamped * cos(angle)).toFloat()
                    val y = center.y + (radius * clamped * sin(angle)).toFloat()
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }
            drawPath(
                dataPath,
                brush = Brush.radialGradient(
                    colors = listOf(AccentPink.copy(alpha = 0.36f), ext.accent.copy(alpha = 0.24f)),
                    center = center,
                    radius = radius
                )
            )
            drawPath(dataPath, color = ext.accent, style = Stroke(width = 3.5f))

            // Vertex markers
            animatedScores.forEachIndexed { i, clamped ->
                val angle = -PI / 2 + (2 * PI * i) / count
                val pt = Offset(
                    center.x + (radius * clamped * cos(angle)).toFloat(),
                    center.y + (radius * clamped * sin(angle)).toFloat()
                )
                drawCircle(color = AccentPink, radius = 4.5f, center = pt)
            }
        }
    }
}
