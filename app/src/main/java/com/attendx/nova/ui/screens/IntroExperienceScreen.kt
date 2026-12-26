package com.attendx.nova.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.attendx.nova.data.EntryFlowRouter
import com.attendx.nova.ui.components.MotionPolicy
import com.attendx.nova.ui.components.novaPressFeedback
import com.attendx.nova.ui.components.rememberNovaInteractionSource
import com.attendx.nova.ui.components.rememberSystemAnimatorScale
import com.attendx.nova.ui.theme.AnimationMode
import com.attendx.nova.ui.theme.InstrumentSans
import com.attendx.nova.ui.theme.LocalAnimationMode
import com.attendx.nova.ui.theme.PlusJakartaSans
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class IntroParticle(
    val xFrac: Float,
    val yFrac: Float,
    val radiusDp: Float,
    val baseAlpha: Float,
    val color: Color,
    val driftSpeed: Float,
    val phase: Float
)

private const val INTRO_EYEBROW_TEXT = "LET’S BEGIN"

private enum class IntroPhase {
    EYEBROW,
    CYCLING,
    SETTLED
}

@Composable
private fun rememberIntroIsResumed(): Boolean {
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
 * Native post-setup cinematic intro experience displayed ONCE after Step 7 ("Enter Dashboard")
 * before opening the Home dashboard.
 *
 * Sequence:
 * 1. Dark purple/navy gradient with violet & pink radial glows + drifting particles.
 * 2. Letter-by-letter "LET’S BEGIN" reveal rising from blurred transparency.
 * 3. Smooth cycle through Present -> Organized -> In Charge -> On Track -> Leading.
 * 4. Spring-like settle onto the user's first name (fallback "Rep") with animated
 *    lavender, pink, and blue gradient shine.
 * 5. Reveal "TOGETHER." and a rounded glass-style "Go →" button.
 * 6. Gentle floating drift; on Go, zooms, blurs (API 31+), and fades to black once.
 *
 * Respects AttendX Nova's AnimationMode and OS reduced-motion setting: when Off, displays the
 * complete final state and Go button immediately without continuous motion.
 */
@Composable
fun IntroExperienceScreen(
    firstName: String,
    onGo: () -> Unit
) {
    val displayFirstName = remember(firstName) { firstName.trim().ifBlank { EntryFlowRouter.INTRO_FALLBACK_NAME } }
    val appAnimMode = LocalAnimationMode.current
    val systemScale = rememberSystemAnimatorScale()
    val effectiveMode = MotionPolicy.resolveEffectiveMode(appAnimMode, systemScale)
    val reducedMotion = effectiveMode == AnimationMode.OFF
    val isResumed = rememberIntroIsResumed()
    val ambientActive = isResumed && !reducedMotion
    val scope = rememberCoroutineScope()

    val words = EntryFlowRouter.INTRO_CYCLING_WORDS

    // Choreography states
    var phase by remember(reducedMotion) {
        mutableStateOf(if (reducedMotion) IntroPhase.SETTLED else IntroPhase.EYEBROW)
    }
    var activeWordIndex by remember { mutableIntStateOf(0) }
    var showTogetherAndGo by remember(reducedMotion) { mutableStateOf(reducedMotion) }

    val letterProgress = remember(reducedMotion) {
        List(INTRO_EYEBROW_TEXT.length) {
            Animatable(if (reducedMotion) 1f else 0f)
        }
    }
    val nameRevealScale = remember(reducedMotion) { Animatable(if (reducedMotion) 1f else 0.78f) }
    val nameRevealAlpha = remember(reducedMotion) { Animatable(if (reducedMotion) 1f else 0f) }
    val nameRevealOffsetY = remember(reducedMotion) { Animatable(if (reducedMotion) 0f else 26f) }
    val togetherAlpha = remember(reducedMotion) { Animatable(if (reducedMotion) 1f else 0f) }
    val togetherOffsetY = remember(reducedMotion) { Animatable(if (reducedMotion) 0f else 18f) }

    // Exit choreography (zoom + blur + fade to black) with strict single-navigation guard
    var isExiting by remember { mutableStateOf(false) }
    var navigationDispatched by remember { mutableStateOf(false) }
    val exitZoom = remember { Animatable(1f) }
    val exitBlurDp = remember { Animatable(0f) }
    val exitBlackout = remember { Animatable(0f) }

    fun triggerGo() {
        if (isExiting || navigationDispatched) return
        isExiting = true
        if (reducedMotion) {
            navigationDispatched = true
            onGo()
            return
        }
        scope.launch {
            launch {
                exitZoom.animateTo(1.18f, tween(480, easing = FastOutSlowInEasing))
            }
            launch {
                exitBlurDp.animateTo(18f, tween(480, easing = FastOutSlowInEasing))
            }
            exitBlackout.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
            if (!navigationDispatched) {
                navigationDispatched = true
                onGo()
            }
        }
    }

    LaunchedEffect(reducedMotion, effectiveMode) {
        if (reducedMotion) {
            phase = IntroPhase.SETTLED
            showTogetherAndGo = true
            letterProgress.forEach { it.snapTo(1f) }
            nameRevealScale.snapTo(1f)
            nameRevealAlpha.snapTo(1f)
            nameRevealOffsetY.snapTo(0f)
            togetherAlpha.snapTo(1f)
            togetherOffsetY.snapTo(0f)
            return@LaunchedEffect
        }

        // Wait cleanly if started while paused/backgrounded
        val staggerMs = if (effectiveMode == AnimationMode.HIGH) 58L else 48L
        val letterDuration = if (effectiveMode == AnimationMode.HIGH) 480 else 380

        // 1. Letter-by-letter "LET’S BEGIN" reveal
        letterProgress.forEachIndexed { idx, anim ->
            launch {
                delay(160L + idx * staggerMs)
                anim.animateTo(1f, tween(letterDuration, easing = FastOutSlowInEasing))
            }
        }
        delay(160L + INTRO_EYEBROW_TEXT.length * staggerMs + letterDuration + 180L)

        // 2. Cycle through Present -> Organized -> In Charge -> On Track -> Leading
        phase = IntroPhase.CYCLING
        val wordHoldMs = if (effectiveMode == AnimationMode.HIGH) 760L else 620L
        for (i in words.indices) {
            activeWordIndex = i
            delay(wordHoldMs)
        }

        // 3. Settle on the user's first name with spring reveal
        phase = IntroPhase.SETTLED
        launch {
            nameRevealAlpha.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        }
        launch {
            nameRevealOffsetY.animateTo(
                0f,
                spring(dampingRatio = 0.68f, stiffness = 220f)
            )
        }
        nameRevealScale.animateTo(
            1f,
            spring(dampingRatio = 0.58f, stiffness = 210f)
        )

        // 4. Reveal "TOGETHER." and the glass-style "Go →" button
        delay(180L)
        showTogetherAndGo = true
        launch {
            togetherOffsetY.animateTo(0f, tween(420, easing = FastOutSlowInEasing))
        }
        togetherAlpha.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
    }

    // Continuous decorative motion — paused automatically when not resumed or reduced motion
    val infiniteClock = if (ambientActive) {
        val transition = rememberInfiniteTransition(label = "post_setup_intro_ambient")
        val p by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(if (effectiveMode == AnimationMode.HIGH) 7200 else 9600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "ambient_cycle"
        )
        p
    } else 0f

    val floatOffsetY = if (ambientActive) sin(infiniteClock * 2f * PI).toFloat() * 6f else 0f
    val shineShift = if (ambientActive) infiniteClock else 0.35f

    val particles = remember {
        listOf(
            IntroParticle(0.11f, 0.16f, 2.2f, 0.42f, Color(0xFFC4B5FD), 1f, 0.4f),
            IntroParticle(0.86f, 0.14f, 2.6f, 0.38f, Color(0xFFF472B6), 1f, 1.3f),
            IntroParticle(0.24f, 0.42f, 1.8f, 0.30f, Color(0xFF93C5FD), 2f, 2.2f),
            IntroParticle(0.79f, 0.36f, 2.0f, 0.34f, Color(0xFFC084FC), 1f, 3.1f),
            IntroParticle(0.16f, 0.74f, 2.4f, 0.36f, Color(0xFFF472B6), 1f, 0.9f),
            IntroParticle(0.68f, 0.78f, 2.1f, 0.32f, Color(0xFF60A5FA), 2f, 4.0f),
            IntroParticle(0.45f, 0.22f, 1.6f, 0.26f, Color(0xFFE9D5FF), 1f, 2.7f),
            IntroParticle(0.92f, 0.62f, 1.9f, 0.30f, Color(0xFF818CF8), 1f, 5.1f),
            IntroParticle(0.36f, 0.86f, 2.0f, 0.28f, Color(0xFFC4B5FD), 1f, 1.9f),
            IntroParticle(0.58f, 0.11f, 1.7f, 0.25f, Color(0xFFF9A8D4), 2f, 3.7f),
            IntroParticle(0.08f, 0.56f, 1.5f, 0.24f, Color(0xFF60A5FA), 1f, 4.6f),
            IntroParticle(0.73f, 0.54f, 1.8f, 0.28f, Color(0xFFE879F9), 1f, 0.2f)
        )
    }

    val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && exitBlurDp.value > 0.2f) {
        Modifier.blur(exitBlurDp.value.dp)
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF070412))
            .testTag("post_setup_intro_screen")
    ) {
        // Scene container with zoom + blur exit choreography
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = exitZoom.value
                    scaleY = exitZoom.value
                }
                .then(blurModifier)
        ) {
            // 1. Dark purple/navy gradient backdrop with violet & pink radial glows
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val w = size.width
                        val h = size.height
                        val maxDim = maxOf(w, h)
                        val baseGradient = Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF090517),
                                Color(0xFF170B33),
                                Color(0xFF100A2B),
                                Color(0xFF091226)
                            )
                        )
                        val violetGlow = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF8B5CF6).copy(alpha = 0.42f),
                                Color(0xFF6D28D9).copy(alpha = 0.16f),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.28f, h * 0.30f),
                            radius = maxDim * 0.62f
                        )
                        val pinkGlow = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFEC4899).copy(alpha = 0.34f),
                                Color(0xFFA855F7).copy(alpha = 0.12f),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.78f, h * 0.62f),
                            radius = maxDim * 0.56f
                        )
                        val blueGlow = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF3B82F6).copy(alpha = 0.22f),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.42f, h * 0.88f),
                            radius = maxDim * 0.52f
                        )
                        onDrawBehind {
                            drawRect(baseGradient)
                            drawRect(violetGlow)
                            drawRect(pinkGlow)
                            drawRect(blueGlow)
                        }
                    }
            )

            // Subtle breathing glow overlay + floating particles (decorative, hidden from TalkBack)
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .clearAndSetSemantics { }
            ) {
                val w = size.width
                val h = size.height
                val pulse = if (ambientActive) 0.85f + 0.15f * sin(infiniteClock * 2f * PI).toFloat() else 0.9f
                val maxDim = maxOf(w, h)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFC084FC).copy(alpha = 0.12f * pulse),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.5f, h * 0.46f),
                        radius = maxDim * 0.40f
                    ),
                    radius = maxDim * 0.40f,
                    center = Offset(w * 0.5f, h * 0.46f)
                )

                particles.forEach { p ->
                    val theta = infiniteClock * 2f * PI.toFloat() * p.driftSpeed + p.phase
                    val dx = if (ambientActive) cos(theta) * 14.dp.toPx() else 0f
                    val dy = if (ambientActive) sin(theta) * 20.dp.toPx() else 0f
                    val twinkle = if (ambientActive) 0.62f + 0.38f * sin(theta * 1.5f) else 0.8f
                    drawCircle(
                        color = p.color.copy(alpha = p.baseAlpha * twinkle),
                        radius = p.radiusDp.dp.toPx(),
                        center = Offset(w * p.xFrac + dx, h * p.yFrac + dy)
                    )
                }
            }

            // Main centered content with gentle floating drift
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                contentAlignment = Alignment.Center
            ) {
                val compactWidth = maxWidth < 360.dp
                val nameFontSize = when {
                    displayFirstName.length >= 14 -> if (compactWidth) 34.sp else 40.sp
                    displayFirstName.length >= 10 -> if (compactWidth) 40.sp else 48.sp
                    else -> if (compactWidth) 46.sp else 58.sp
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .graphicsLayer { translationY = floatOffsetY.dp.toPx() },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    // 2. Letter-by-letter "LET’S BEGIN" reveal
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .semantics(mergeDescendants = true) {
                                contentDescription = "Let's begin"
                                heading()
                            }
                            .testTag("intro_lets_begin")
                    ) {
                        INTRO_EYEBROW_TEXT.forEachIndexed { idx, ch ->
                            val prog = letterProgress[idx].value
                            val letterBlur = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !reducedMotion && prog < 0.99f) {
                                Modifier.blur(((1f - prog) * 10f).dp)
                            } else {
                                Modifier
                            }
                            Text(
                                text = if (ch == ' ') "\u00A0" else ch.toString(),
                                style = TextStyle(
                                    fontFamily = InstrumentSans,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = if (compactWidth) 13.sp else 15.sp,
                                    letterSpacing = if (compactWidth) 3.sp else 4.2.sp,
                                    color = Color(0xFFE9DDFF).copy(alpha = prog.coerceIn(0f, 1f))
                                ),
                                modifier = Modifier
                                    .graphicsLayer {
                                        translationY = (1f - prog) * 18.dp.toPx()
                                    }
                                    .then(letterBlur)
                                    .clearAndSetSemantics { }
                            )
                        }
                    }

                    Spacer(Modifier.height(28.dp))

                    // 3 & 4. Cycling identity words -> spring settle onto user's first name with animated gradient shine
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = if (compactWidth) 74.dp else 92.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        when (phase) {
                            IntroPhase.EYEBROW -> {
                                Spacer(Modifier.height(1.dp))
                            }

                            IntroPhase.CYCLING -> {
                                val currentWord = words[activeWordIndex.coerceIn(0, words.lastIndex)]
                                AnimatedContent(
                                    targetState = currentWord,
                                    transitionSpec = {
                                        (fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                                            slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it / 3 }) togetherWith
                                            (fadeOut(tween(200, easing = FastOutSlowInEasing)) +
                                                slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { -it / 3 })
                                    },
                                    label = "intro_cycling_word"
                                ) { word ->
                                    Text(
                                        text = word,
                                        style = TextStyle(
                                            fontFamily = PlusJakartaSans,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = if (compactWidth) 34.sp else 44.sp,
                                            lineHeight = if (compactWidth) 40.sp else 52.sp,
                                            letterSpacing = (-0.8).sp,
                                            color = Color.White.copy(alpha = 0.94f),
                                            shadow = Shadow(
                                                color = Color(0xFFA855F7).copy(alpha = 0.55f),
                                                blurRadius = 24f
                                            )
                                        ),
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("intro_cycling_word_text")
                                    )
                                }
                            }

                            IntroPhase.SETTLED -> {
                                // Animated lavender, pink, and blue gradient shine sweeping across the name
                                val shimmerSpan = 520f
                                val startX = (shineShift * 2f - 0.5f) * shimmerSpan
                                val nameGradientBrush = Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFFC4B5FD), // lavender
                                        Color(0xFFF472B6), // pink
                                        Color(0xFF60A5FA), // blue
                                        Color(0xFFE9D5FF), // bright lavender highlight
                                        Color(0xFFF472B6), // pink
                                        Color(0xFFC4B5FD)  // lavender
                                    ),
                                    start = Offset(startX, 0f),
                                    end = Offset(startX + shimmerSpan, 140f),
                                    tileMode = TileMode.Mirror
                                )
                                Text(
                                    text = displayFirstName,
                                    style = TextStyle(
                                        fontFamily = PlusJakartaSans,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = nameFontSize,
                                        lineHeight = nameFontSize * 1.12f,
                                        letterSpacing = (-1.2).sp,
                                        brush = nameGradientBrush
                                    ),
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .graphicsLayer {
                                            scaleX = nameRevealScale.value
                                            scaleY = nameRevealScale.value
                                            alpha = nameRevealAlpha.value
                                            translationY = nameRevealOffsetY.value.dp.toPx()
                                        }
                                        .semantics {
                                            heading()
                                            contentDescription = displayFirstName
                                        }
                                        .testTag("intro_user_name_text")
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // 5. "TOGETHER." subtitle
                    Text(
                        text = "TOGETHER.",
                        style = TextStyle(
                            fontFamily = InstrumentSans,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (compactWidth) 14.sp else 16.sp,
                            letterSpacing = if (compactWidth) 4.2.sp else 5.6.sp,
                            color = Color(0xFFDCD2F7)
                        ),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .alpha(if (showTogetherAndGo) togetherAlpha.value else 0f)
                            .graphicsLayer {
                                translationY = togetherOffsetY.value.dp.toPx()
                            }
                            .testTag("intro_together_text")
                    )

                    Spacer(Modifier.height(42.dp))

                    // Rounded glass-style "Go →" button
                    val goInteraction = rememberNovaInteractionSource()
                    val goEnabled = showTogetherAndGo && !isExiting
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFF8B5CF6).copy(alpha = 0.22f),
                        border = BorderStroke(
                            width = 1.25.dp,
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFFC4B5FD).copy(alpha = 0.72f),
                                    Color(0xFFF472B6).copy(alpha = 0.68f),
                                    Color(0xFF60A5FA).copy(alpha = 0.65f)
                                )
                            )
                        ),
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .alpha(if (showTogetherAndGo) togetherAlpha.value else 0f)
                            .graphicsLayer {
                                translationY = togetherOffsetY.value.dp.toPx()
                            }
                            .heightIn(min = 54.dp)
                            .widthIn(min = 168.dp)
                            .novaPressFeedback(goInteraction)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(
                                enabled = goEnabled,
                                interactionSource = goInteraction,
                                indication = null,
                                role = Role.Button,
                                onClick = ::triggerGo
                            )
                            .semantics {
                                contentDescription = "Go to Home dashboard"
                            }
                            .testTag("post_setup_intro_go_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            Color(0xFF7C3AED).copy(alpha = 0.30f),
                                            Color(0xFFDB2777).copy(alpha = 0.22f),
                                            Color(0xFF2563EB).copy(alpha = 0.18f)
                                        )
                                    )
                                )
                                .padding(horizontal = 34.dp, vertical = 15.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "Go",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp
                                ),
                                color = Color.White
                            )
                            Spacer(Modifier.width(10.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Fade-to-black curtain for the Go exit transition
        if (exitBlackout.value > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = exitBlackout.value.coerceIn(0f, 1f)))
            )
        }
    }
}
