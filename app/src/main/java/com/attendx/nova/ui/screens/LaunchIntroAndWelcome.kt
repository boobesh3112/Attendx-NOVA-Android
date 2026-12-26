package com.attendx.nova.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.attendx.nova.ui.components.novaPressFeedback
import com.attendx.nova.ui.components.rememberNovaInteractionSource
import com.attendx.nova.ui.theme.AnimationMode
import com.attendx.nova.ui.theme.IntroEyebrowStyle
import com.attendx.nova.ui.theme.IntroWordmarkStyle
import com.attendx.nova.ui.theme.LocalAnimationMode
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class AmbientParticle(
    val xFrac: Float,
    val yFrac: Float,
    val radiusDp: Float,
    val alpha: Float,
    val color: Color,
    val phaseOffset: Float
)

@Composable
private fun rememberIsResumed(): Boolean {
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumed by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> resumed = true
                Lifecycle.Event.ON_PAUSE -> resumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return resumed
}

/**
 * Futuristic "STEP INTO ATTENDX" launch intro matching Reference Image 2 and
 * `Stitch Designs/launch_intro_motion_storyboard` (~2.4s total in Balanced/High;
 * immediate calm fade in Off / reduced motion). Stops ambient drift when paused.
 */
@Composable
fun StepIntoAttendXIntroScreen(
    onFinished: () -> Unit
) {
    val animMode = LocalAnimationMode.current
    val isResumed = rememberIsResumed()
    val effectiveMode = if (isResumed) animMode else AnimationMode.OFF

    val stepIntoProgress = remember { Animatable(if (animMode == AnimationMode.OFF) 1f else 0f) }
    val wordmarkWipe = remember { Animatable(if (animMode == AnimationMode.OFF) 1f else 0f) }
    val glowPulse = remember { Animatable(if (animMode == AnimationMode.OFF) 0.55f else 0f) }
    val subtitleAlpha = remember { Animatable(if (animMode == AnimationMode.OFF) 0.45f else 0f) }
    val exitAlpha = remember { Animatable(1f) }
    var finished by remember { mutableStateOf(false) }

    fun finishOnce() {
        if (!finished) {
            finished = true
            onFinished()
        }
    }

    LaunchedEffect(animMode) {
        when (animMode) {
            AnimationMode.OFF -> {
                stepIntoProgress.snapTo(1f)
                wordmarkWipe.snapTo(1f)
                glowPulse.snapTo(0.5f)
                subtitleAlpha.snapTo(0.45f)
                delay(320)
                finishOnce()
            }

            AnimationMode.BALANCED -> {
                stepIntoProgress.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
                wordmarkWipe.animateTo(1f, tween(820, easing = FastOutSlowInEasing))
                glowPulse.animateTo(0.85f, tween(340, easing = FastOutSlowInEasing))
                subtitleAlpha.animateTo(0.48f, tween(280))
                delay(360)
                exitAlpha.animateTo(0f, tween(320, easing = FastOutSlowInEasing))
                finishOnce()
            }

            AnimationMode.HIGH -> {
                stepIntoProgress.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
                wordmarkWipe.animateTo(1f, tween(980, easing = FastOutSlowInEasing))
                glowPulse.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
                subtitleAlpha.animateTo(0.55f, tween(300))
                delay(420)
                exitAlpha.animateTo(0f, tween(360, easing = FastOutSlowInEasing))
                finishOnce()
            }
        }
    }

    val driftPhase = if (effectiveMode != AnimationMode.OFF) {
        val transition = rememberInfiniteTransition(label = "intro_drift")
        val p by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(if (effectiveMode == AnimationMode.HIGH) 5600 else 8000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "intro_phase"
        )
        p
    } else 0f

    val particles = remember {
        listOf(
            AmbientParticle(0.14f, 0.22f, 2.0f, 0.36f, Color(0xFF5ECAA2), 0.3f),
            AmbientParticle(0.84f, 0.18f, 2.2f, 0.30f, Color(0xFFB36CFF), 1.4f),
            AmbientParticle(0.28f, 0.72f, 1.8f, 0.28f, Color(0xFF60A5FA), 2.1f),
            AmbientParticle(0.76f, 0.68f, 2.4f, 0.34f, Color(0xFFE066C0), 0.9f),
            AmbientParticle(0.46f, 0.15f, 1.5f, 0.24f, Color(0xFF9CA3AF), 3.0f),
            AmbientParticle(0.62f, 0.84f, 1.8f, 0.30f, Color(0xFF5ECAA2), 2.7f),
            AmbientParticle(0.18f, 0.50f, 1.6f, 0.25f, Color(0xFFB36CFF), 4.1f),
            AmbientParticle(0.90f, 0.44f, 1.9f, 0.28f, Color(0xFF60A5FA), 5.0f)
        )
    }

    val wordmarkGradient = remember {
        Brush.horizontalGradient(
            colors = listOf(
                Color(0xFF9F7AEA),
                Color(0xFFEC4899),
                Color(0xFFC084FC),
                Color(0xFF38BDF8),
                Color(0xFF5DCBA0)
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(exitAlpha.value)
            .background(Color(0xFF06060C))
            .testTag("step_into_intro_screen")
    ) {
        // Static radial atmosphere & rays cached per size; only flare/particles animate per frame
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val cx = w / 2f
                    val cy = h / 2f
                    val maxDim = maxOf(w, h)
                    val mistEmeraldCenter = Offset(w * 0.12f, h * 0.12f)
                    val mistEmeraldRadius = maxDim * 0.55f
                    val mistEmeraldBrush = Brush.radialGradient(
                        colors = listOf(Color(0xFF103F31).copy(alpha = 0.55f), Color.Transparent),
                        center = mistEmeraldCenter,
                        radius = mistEmeraldRadius
                    )
                    val mistVioletCenter = Offset(w * 0.72f, h * 0.56f)
                    val mistVioletRadius = maxDim * 0.55f
                    val mistVioletBrush = Brush.radialGradient(
                        colors = listOf(Color(0xFF2F1854).copy(alpha = 0.62f), Color.Transparent),
                        center = mistVioletCenter,
                        radius = mistVioletRadius
                    )
                    val mistBlueCenter = Offset(w * 0.28f, h * 0.88f)
                    val mistBlueRadius = maxDim * 0.5f
                    val mistBlueBrush = Brush.radialGradient(
                        colors = listOf(Color(0xFF102447).copy(alpha = 0.45f), Color.Transparent),
                        center = mistBlueCenter,
                        radius = mistBlueRadius
                    )
                    val rayCount = if (effectiveMode == AnimationMode.OFF) 6 else 10
                    val rayEnds = List(rayCount) { i ->
                        val angle = (i.toDouble() / rayCount.toDouble()) * PI * 2.0 + 0.25
                        Offset(
                            cx + cos(angle).toFloat() * maxDim * 0.9f,
                            cy + sin(angle).toFloat() * maxDim * 0.9f
                        )
                    }
                    val flareBaseBrush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xFFB36CFF),
                            Color(0xFFE9E2FF),
                            Color(0xFF5DCBA0),
                            Color.Transparent
                        )
                    )
                    onDrawBehind {
                        drawCircle(brush = mistEmeraldBrush, center = mistEmeraldCenter, radius = mistEmeraldRadius)
                        drawCircle(brush = mistVioletBrush, center = mistVioletCenter, radius = mistVioletRadius)
                        drawCircle(brush = mistBlueBrush, center = mistBlueCenter, radius = mistBlueRadius)

                        rayEnds.forEach { end ->
                            drawLine(
                                color = Color(0xFF8B74E8).copy(alpha = 0.08f),
                                start = Offset(cx, cy),
                                end = end,
                                strokeWidth = 1.2f
                            )
                        }

                        val flareAlpha = glowPulse.value * 0.34f
                        if (flareAlpha > 0.01f) {
                            drawRect(
                                brush = flareBaseBrush,
                                topLeft = Offset(w * 0.04f, cy - 2f),
                                size = Size(w * 0.92f, 4f),
                                alpha = flareAlpha
                            )
                        }

                        particles.forEach { p ->
                            val dx = if (effectiveMode != AnimationMode.OFF) {
                                sin(driftPhase + p.phaseOffset) * 10f
                            } else 0f
                            val dy = if (effectiveMode != AnimationMode.OFF) {
                                cos(driftPhase + p.phaseOffset) * 14f
                            } else 0f
                            drawCircle(
                                color = p.color.copy(alpha = p.alpha),
                                radius = p.radiusDp.dp.toPx(),
                                center = Offset(w * p.xFrac + dx, h * p.yFrac + dy)
                            )
                        }
                    }
                }
        )

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 20.dp)
                .semantics { contentDescription = "Step into AttendX" },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Letter-by-letter staggered "STEP INTO"
            val label = "STEP INTO"
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                label.forEachIndexed { idx, ch ->
                    val charThreshold = idx.toFloat() / label.length.toFloat()
                    val charAlpha = ((stepIntoProgress.value - charThreshold * 0.7f) / 0.3f).coerceIn(0f, 1f)
                    Text(
                        text = ch.toString(),
                        style = IntroEyebrowStyle,
                        color = Color(0xFFE7E5F5).copy(alpha = charAlpha * 0.90f)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Glowing futuristic ATTENDX wordmark with left-to-right wipe (GPU-cheap halo; no RenderEffect blur)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.drawBehind {
                    val haloAlpha = glowPulse.value * 0.42f * wordmarkWipe.value
                    if (haloAlpha > 0.01f) {
                        val rx = size.width * 0.62f
                        drawOval(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFB36CFF).copy(alpha = haloAlpha),
                                    Color(0xFF5DCBA0).copy(alpha = haloAlpha * 0.45f),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = rx
                            ),
                            topLeft = Offset(center.x - rx, center.y - size.height * 0.95f),
                            size = Size(rx * 2f, size.height * 1.9f)
                        )
                    }
                }
            ) {
                Text(
                    text = "ATTENDX",
                    maxLines = 1,
                    softWrap = false,
                    style = IntroWordmarkStyle.copy(
                        brush = wordmarkGradient,
                        shadow = Shadow(
                            color = Color(0xFFB36CFF).copy(alpha = 0.58f * glowPulse.value),
                            offset = Offset.Zero,
                            blurRadius = 26f
                        )
                    ),
                    modifier = Modifier
                        .drawWithContent {
                            clipRect(right = size.width * wordmarkWipe.value) {
                                this@drawWithContent.drawContent()
                            }
                        }
                        .semantics { heading() }
                )
            }

            Spacer(Modifier.height(12.dp))

            // Subtle misty subtitle matching Image 2 (soft alpha instead of RenderEffect blur)
            Text(
                text = "STUDENT MANAGEMENT",
                style = IntroEyebrowStyle.copy(
                    fontSize = 11.sp,
                    letterSpacing = 3.8.sp
                ),
                color = Color(0xFFBFC8D8).copy(alpha = subtitleAlpha.value * 0.92f)
            )
        }

        // Accessible skip button (immediately usable, 48dp minimum touch target)
        TextButton(
            onClick = { finishOnce() },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
                .testTag("skip_splash_button")
        ) {
            Text(
                text = "Skip Intro",
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFFD2BBFF).copy(alpha = 0.85f)
            )
        }
    }
}

/**
 * ClassRep Attendance Manager Welcome Screen matching Reference Image 1 and
 * `Stitch Designs/classrep_welcome` with purple gradient glass card, circular checkmark
 * reveal, progress line, and "Get Started ->" button.
 */
@Composable
fun ClassRepWelcomeScreen(
    onGetStarted: () -> Unit
) {
    val animMode = LocalAnimationMode.current
    val isResumed = rememberIsResumed()
    val effectiveMode = if (isResumed) animMode else AnimationMode.OFF

    val cardAlpha = remember { Animatable(if (animMode == AnimationMode.OFF) 1f else 0f) }
    val cardScale = remember { Animatable(if (animMode == AnimationMode.OFF) 1f else 0.94f) }
    val checkProgress = remember { Animatable(if (animMode == AnimationMode.OFF) 1f else 0f) }
    val barProgress = remember { Animatable(if (animMode == AnimationMode.OFF) 1f else 0f) }

    LaunchedEffect(animMode) {
        if (animMode == AnimationMode.OFF) {
            cardAlpha.snapTo(1f)
            cardScale.snapTo(1f)
            checkProgress.snapTo(1f)
            barProgress.snapTo(1f)
        } else {
            cardAlpha.animateTo(1f, tween(300, easing = FastOutSlowInEasing))
            cardScale.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
            checkProgress.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
            barProgress.animateTo(1f, tween(480, easing = FastOutSlowInEasing))
        }
    }

    val drift = if (effectiveMode != AnimationMode.OFF) {
        val inf = rememberInfiniteTransition(label = "welcome_ambient")
        val v by inf.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing)),
            label = "welcome_drift"
        )
        v
    } else 0f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF45128E),
                        Color(0xFF5D1AA6),
                        Color(0xFF3E107A)
                    )
                )
            )
            .testTag("classrep_welcome_screen")
    ) {
        // Subtle atmospheric orbs & floating particles (cached radial brushes per layout size)
        val dots = remember {
            listOf(
                Triple(0.16f, 0.20f, 3.2f),
                Triple(0.84f, 0.28f, 4.0f),
                Triple(0.12f, 0.72f, 2.8f),
                Triple(0.78f, 0.78f, 3.6f),
                Triple(0.62f, 0.86f, 2.5f)
            )
        }
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val topCenter = Offset(w * 0.5f, h * 0.22f)
                    val topRadius = w * 0.72f
                    val topBrush = Brush.radialGradient(
                        colors = listOf(Color(0xFFA855F7).copy(alpha = 0.28f), Color.Transparent),
                        center = topCenter,
                        radius = topRadius
                    )
                    val bottomCenter = Offset(w * 0.85f, h * 0.78f)
                    val bottomRadius = w * 0.55f
                    val bottomBrush = Brush.radialGradient(
                        colors = listOf(Color(0xFFEC4899).copy(alpha = 0.16f), Color.Transparent),
                        center = bottomCenter,
                        radius = bottomRadius
                    )
                    onDrawBehind {
                        drawCircle(brush = topBrush, center = topCenter, radius = topRadius)
                        drawCircle(brush = bottomBrush, center = bottomCenter, radius = bottomRadius)
                        dots.forEachIndexed { idx, (xf, yf, r) ->
                            val dx = if (effectiveMode != AnimationMode.OFF) sin(drift + idx * 1.4f) * 9f else 0f
                            val dy = if (effectiveMode != AnimationMode.OFF) cos(drift + idx * 1.1f) * 12f else 0f
                            drawCircle(
                                color = Color.White.copy(alpha = 0.34f),
                                radius = r.dp.toPx(),
                                center = Offset(w * xf + dx, h * yf + dy)
                            )
                        }
                    }
                }
        )

        // Centered Rounded Glass Card (matching Image 1)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .scale(cardScale.value)
                    .alpha(cardAlpha.value)
                    .clip(RoundedCornerShape(30.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF421C70).copy(alpha = 0.82f),
                                Color(0xFF281047).copy(alpha = 0.88f)
                            )
                        )
                    )
                    .border(
                        1.dp,
                        Color.White.copy(alpha = 0.16f),
                        RoundedCornerShape(30.dp)
                    )
                    .padding(horizontal = 28.dp, vertical = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                Text(
                    text = "ATTENDX NOVA",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 2.6.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = Color(0xFFD9C7F7).copy(alpha = 0.78f)
                )

                // Circular checkmark logo badge with stroke reveal
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.22f),
                                    Color(0xFF6B3AA8).copy(alpha = 0.34f)
                                )
                            )
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(54.dp)) {
                        val s = size.minDimension
                        val stroke = Stroke(width = 4.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        // Outer partial ring sweep
                        drawArc(
                            color = Color.White,
                            startAngle = -65f,
                            sweepAngle = 315f * checkProgress.value,
                            useCenter = false,
                            style = stroke
                        )
                        // Check stroke revealed smoothly
                        val checkPath = Path().apply {
                            moveTo(s * 0.28f, s * 0.50f)
                            lineTo(s * 0.44f, s * 0.66f)
                            lineTo(s * 0.73f, s * 0.34f)
                        }
                        val pm = PathMeasure().apply { setPath(checkPath, false) }
                        val drawn = Path()
                        pm.getSegment(0f, pm.length * checkProgress.value, drawn, true)
                        drawPath(drawn, color = Color.White, style = stroke)
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "ClassRep",
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.5).sp
                        ),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = "Attendance Manager",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Normal),
                        color = Color(0xFFE9DDFF).copy(alpha = 0.9f),
                        textAlign = TextAlign.Center
                    )
                }

                // Slim progress reveal line (matching Image 1)
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.74f)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.2f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(barProgress.value)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.88f))
                    )
                }

                Spacer(Modifier.height(4.dp))

                val getStartedInteraction = rememberNovaInteractionSource()
                // Soft frosted "Get Started ->" button matching Image 1
                Surface(
                    onClick = onGetStarted,
                    interactionSource = getStartedInteraction,
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFCBB6E8).copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth(0.84f)
                        .height(52.dp)
                        .novaPressFeedback(
                            interactionSource = getStartedInteraction,
                            pressedScale = 0.96f,
                            glowColor = Color(0xFFA855F7),
                            playHapticOnPress = true
                        )
                        .testTag("welcome_get_started_button")
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Get Started",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF4C1D95)
                        )
                        Spacer(Modifier.size(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = Color(0xFF4C1D95),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
