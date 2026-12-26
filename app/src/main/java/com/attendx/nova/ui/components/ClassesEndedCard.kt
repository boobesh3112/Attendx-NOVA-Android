package com.attendx.nova.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.R
import com.attendx.nova.ui.theme.AnimationMode
import com.attendx.nova.ui.theme.ClassesEndedBorder
import com.attendx.nova.ui.theme.ClassesEndedSubtitle
import com.attendx.nova.ui.theme.ClassesEndedSurfaceBottom
import com.attendx.nova.ui.theme.ClassesEndedSurfaceTop
import com.attendx.nova.ui.theme.LocalAnimationMode
import com.attendx.nova.ui.theme.StatusPresent
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * End-of-day Home status card displayed strictly when all scheduled classes for the current local
 * date have ended (`ScheduleDayStatus.AFTER_CLASS`). Intentionally does not imply that attendance
 * was marked or saved.
 */
@Composable
fun ClassesEndedCard(
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val animMode = LocalAnimationMode.current
    val systemScale = rememberSystemAnimatorScale()
    val effectiveMode = MotionPolicy.resolveEffectiveMode(animMode, systemScale)
    val animate = effectiveMode != AnimationMode.OFF

    val cardAlpha = remember(animate) { Animatable(if (animate) 0f else 1f) }
    val cardOffsetPx = remember(animate) {
        val initialDp = if (animate) MotionPolicy.revealOffsetDp(effectiveMode).coerceAtLeast(12f) else 0f
        Animatable(with(density) { initialDp.dp.toPx() })
    }
    val iconScale = remember(animate) { Animatable(if (animate) 0.84f else 1f) }
    val ringProgress = remember(animate) { Animatable(if (animate) 0f else 1f) }
    val checkProgress = remember(animate) { Animatable(if (animate) 0f else 1f) }

    LaunchedEffect(effectiveMode) {
        if (!animate) {
            cardAlpha.snapTo(1f)
            cardOffsetPx.snapTo(0f)
            iconScale.snapTo(1f)
            ringProgress.snapTo(1f)
            checkProgress.snapTo(1f)
            return@LaunchedEffect
        }
        val revealDuration = if (effectiveMode == AnimationMode.HIGH) 420 else 300
        val ringDuration = if (effectiveMode == AnimationMode.HIGH) 480 else 360
        val checkDuration = if (effectiveMode == AnimationMode.HIGH) 340 else 260

        launch {
            cardAlpha.animateTo(1f, tween(revealDuration, easing = FastOutSlowInEasing))
        }
        launch {
            cardOffsetPx.animateTo(0f, tween(revealDuration, easing = FastOutSlowInEasing))
        }
        launch {
            delay(80L)
            iconScale.animateTo(
                1f,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
            )
        }
        launch {
            delay(80L)
            ringProgress.animateTo(1f, tween(ringDuration, easing = FastOutSlowInEasing))
        }
        launch {
            delay(if (effectiveMode == AnimationMode.HIGH) 300L else 230L)
            checkProgress.animateTo(1f, tween(checkDuration, easing = FastOutSlowInEasing))
        }
    }

    val shape = RoundedCornerShape(24.dp)
    val surfaceBrush = remember {
        Brush.verticalGradient(
            colors = listOf(ClassesEndedSurfaceTop, ClassesEndedSurfaceBottom)
        )
    }

    val checkA11y = context.getString(R.string.cd_classes_ended)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = cardAlpha.value
                translationY = cardOffsetPx.value
            }
            .clip(shape)
            .background(surfaceBrush)
            .border(width = 1.dp, color = ClassesEndedBorder, shape = shape)
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            )
            .testTag("classes_ended_card")
            .padding(horizontal = 24.dp, vertical = 34.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .graphicsLayer {
                        scaleX = iconScale.value
                        scaleY = iconScale.value
                    }
                    .semantics { contentDescription = checkA11y },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(84.dp)) {
                    val strokePx = 4.dp.toPx()
                    val diameter = size.minDimension - strokePx * 2f
                    val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)

                    // Subtle green radial glow behind the outlined badge
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                StatusPresent.copy(alpha = 0.16f * ringProgress.value),
                                Color.Transparent
                            ),
                            center = center,
                            radius = size.minDimension / 2f
                        ),
                        radius = size.minDimension / 2f,
                        center = center
                    )

                    // Outlined green circle sweeping from the top
                    val sweep = 360f * ringProgress.value.coerceIn(0f, 1f)
                    if (sweep > 0f) {
                        drawArc(
                            color = StatusPresent,
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = Size(diameter, diameter),
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }

                    // Progressively stroked checkmark centered inside the circle
                    val p = checkProgress.value.coerceIn(0f, 1f)
                    if (p > 0f) {
                        val fullCheck = Path().apply {
                            moveTo(size.width * 0.31f, size.height * 0.51f)
                            lineTo(size.width * 0.44f, size.height * 0.64f)
                            lineTo(size.width * 0.70f, size.height * 0.38f)
                        }
                        val measure = PathMeasure().apply { setPath(fullCheck, false) }
                        val drawn = Path()
                        measure.getSegment(0f, measure.length * p, drawn, true)
                        drawPath(
                            path = drawn,
                            color = StatusPresent,
                            style = Stroke(
                                width = strokePx,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            Text(
                text = stringResource(R.string.classes_ended_title),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp
                ),
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() }
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = stringResource(R.string.classes_ended_subtitle),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal
                ),
                color = ClassesEndedSubtitle,
                textAlign = TextAlign.Center
            )
        }
    }
}
