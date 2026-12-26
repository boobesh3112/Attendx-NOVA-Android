package com.attendx.nova.ui.components

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.attendx.nova.data.AttendXFeedbackEngine
import com.attendx.nova.data.DeviceCapabilities
import com.attendx.nova.data.HapticPattern
import com.attendx.nova.ui.theme.AccentPink
import com.attendx.nova.ui.theme.AnimationMode
import com.attendx.nova.ui.theme.LocalAnimationMode
import com.attendx.nova.ui.theme.LocalAttendXColors
import kotlinx.coroutines.delay

/** CompositionLocal exposing the user's haptic preference to reusable touch feedback modifiers. */
val LocalHapticsEnabled = staticCompositionLocalOf { true }

/** CompositionLocal exposing whether Android OS reduced-motion is currently active. */
val LocalSystemReducedMotion = staticCompositionLocalOf { false }

/**
 * Pure-JVM motion policy helper governing all animation modes, blur fallbacks,
 * stagger timing, and haptic gating. Safe to unit test directly without an emulator.
 */
object MotionPolicy {

    fun resolveEffectiveMode(appMode: AnimationMode, systemAnimatorScale: Float): AnimationMode =
        if (systemAnimatorScale <= 0f) AnimationMode.OFF else appMode

    fun supportsBlurReveal(sdkInt: Int, mode: AnimationMode): Boolean =
        mode == AnimationMode.HIGH && sdkInt >= Build.VERSION_CODES.S

    fun revealDurationMs(mode: AnimationMode): Int = when (mode) {
        AnimationMode.OFF -> 0
        AnimationMode.BALANCED -> 230
        AnimationMode.HIGH -> 340
    }

    fun staggerDelayMs(index: Int, mode: AnimationMode): Long {
        val clamped = index.coerceAtLeast(0)
        return when (mode) {
            AnimationMode.OFF -> 0L
            AnimationMode.BALANCED -> clamped.coerceAtMost(4) * 28L
            AnimationMode.HIGH -> clamped.coerceAtMost(6) * 42L
        }
    }

    fun revealOffsetDp(mode: AnimationMode): Float = when (mode) {
        AnimationMode.OFF -> 0f
        AnimationMode.BALANCED -> 10f
        AnimationMode.HIGH -> 16f
    }

    fun revealMaxBlurPx(mode: AnimationMode): Float = when (mode) {
        AnimationMode.HIGH -> 10f
        AnimationMode.BALANCED, AnimationMode.OFF -> 0f
    }

    fun chartFillDurationMs(mode: AnimationMode): Int = when (mode) {
        AnimationMode.OFF -> 0
        AnimationMode.BALANCED -> 520
        AnimationMode.HIGH -> 780
    }

    fun barStaggerMs(index: Int, mode: AnimationMode): Int {
        val clamped = index.coerceAtLeast(0)
        return when (mode) {
            AnimationMode.OFF -> 0
            AnimationMode.BALANCED -> clamped.coerceAtMost(6) * 35
            AnimationMode.HIGH -> clamped.coerceAtMost(8) * 55
        }
    }

    fun shouldTriggerHaptic(hapticsEnabled: Boolean, hasVibrator: Boolean): Boolean =
        hapticsEnabled && hasVibrator
}

/**
 * Tracks which scrollable section keys have already played their reveal animation during
 * the current screen visit so scrolling back and forth never replays reveals.
 */
class RevealRegistry {
    private val revealedKeys = mutableSetOf<String>()

    fun hasRevealed(key: String): Boolean = key in revealedKeys

    fun markRevealed(key: String) {
        revealedKeys.add(key)
    }

    fun reset() {
        revealedKeys.clear()
    }
}

@Composable
fun rememberRevealRegistry(scopeKey: Any? = Unit): RevealRegistry =
    remember(scopeKey) { RevealRegistry() }

/** Observes lifecycle resume state so ambient/infinite animations stop when a screen is invisible. */
@Composable
fun rememberIsLifecycleResumed(): Boolean {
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

/** Reads Android's system animator scale safely. */
@Composable
fun rememberSystemAnimatorScale(): Float {
    val context = LocalContext.current
    return remember(context) {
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
}

/**
 * Refined blur-and-rise scroll reveal for sections and cards entering the viewport.
 * - Plays once per screen visit via [registry] (no replay when scrolling back up/down).
 * - Uses native API 31+ RenderEffect blur ONLY in HIGH mode; smoothly falls back to
 *   opacity + vertical offset on older devices or BALANCED mode.
 * - Never shifts layout bounds or delays taps/inputs.
 */
fun Modifier.blurScrollReveal(
    key: String,
    index: Int = 0,
    registry: RevealRegistry? = null
): Modifier = composed {
    val mode = LocalAnimationMode.current
    val density = LocalDensity.current
    val alreadySeen = registry?.hasRevealed(key) == true
    val skipAnim = mode == AnimationMode.OFF || alreadySeen

    val progress = remember(key) { Animatable(if (skipAnim) 1f else 0f) }

    LaunchedEffect(key, mode) {
        if (skipAnim) {
            progress.snapTo(1f)
            registry?.markRevealed(key)
        } else {
            registry?.markRevealed(key)
            val stagger = MotionPolicy.staggerDelayMs(index, mode)
            if (stagger > 0L) delay(stagger)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = MotionPolicy.revealDurationMs(mode),
                    easing = FastOutSlowInEasing
                )
            )
        }
    }

    val offsetPx = with(density) { MotionPolicy.revealOffsetDp(mode).dp.toPx() }
    val useBlur = MotionPolicy.supportsBlurReveal(Build.VERSION.SDK_INT, mode)
    val maxBlurPx = MotionPolicy.revealMaxBlurPx(mode)

    this.graphicsLayer {
        val p = progress.value.coerceIn(0f, 1f)
        alpha = p
        translationY = (1f - p) * offsetPx
        if (useBlur && p < 0.985f && maxBlurPx > 0f) {
            val radius = (1f - p) * maxBlurPx
            renderEffect = if (radius >= 0.6f) {
                RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP)
                    .asComposeRenderEffect()
            } else {
                null
            }
        } else {
            renderEffect = null
        }
    }
}

/**
 * Lightweight press feedback that observes an [InteractionSource] without consuming pointer
 * events, so it never interferes with scrolling, swipe-to-mark gestures, or text input.
 * - Gentle spring scale on press.
 * - Subtle violet-to-pink radial glow emanating near the touch point.
 * - Optional haptic pulse strictly gated on [LocalHapticsEnabled] and device vibrator support.
 */
fun Modifier.novaPressFeedback(
    interactionSource: InteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.97f,
    glowColor: Color? = null,
    playHapticOnPress: Boolean = false
): Modifier = composed {
    if (!enabled) return@composed this

    val mode = LocalAnimationMode.current
    val ext = LocalAttendXColors.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val context = LocalContext.current
    val hasVibrator = remember(context) { DeviceCapabilities.hasVibrator(context) }

    var isPressed by remember { mutableStateOf(false) }
    var pressOrigin by remember { mutableStateOf<Offset?>(null) }
    val glowAlpha = remember { Animatable(0f) }

    LaunchedEffect(interactionSource, mode, hapticsEnabled, hasVibrator, playHapticOnPress) {
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    isPressed = true
                    pressOrigin = interaction.pressPosition
                    if (playHapticOnPress && MotionPolicy.shouldTriggerHaptic(hapticsEnabled, hasVibrator)) {
                        AttendXFeedbackEngine.triggerHaptic(context, HapticPattern.SINGLE, 0.35f)
                    }
                    if (mode != AnimationMode.OFF) {
                        glowAlpha.snapTo(if (mode == AnimationMode.HIGH) 0.28f else 0.18f)
                    }
                }
                is PressInteraction.Release, is PressInteraction.Cancel -> {
                    isPressed = false
                    if (mode != AnimationMode.OFF) {
                        glowAlpha.animateTo(0f, tween(if (mode == AnimationMode.HIGH) 260 else 180))
                    } else {
                        glowAlpha.snapTo(0f)
                    }
                }
            }
        }
    }

    val scale by animateFloatAsState(
        targetValue = if (isPressed && mode != AnimationMode.OFF) pressedScale else 1f,
        animationSpec = if (mode == AnimationMode.OFF) tween(0)
        else spring(dampingRatio = 0.72f, stiffness = 560f),
        label = "nova_press_scale"
    )
    val resolvedGlow = glowColor ?: ext.accent

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .drawWithContent {
            drawContent()
            val a = glowAlpha.value
            if (a > 0.01f && mode != AnimationMode.OFF) {
                val center = pressOrigin ?: Offset(size.width / 2f, size.height / 2f)
                val radius = size.maxDimension * 0.78f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            AccentPink.copy(alpha = a * 0.72f),
                            resolvedGlow.copy(alpha = a),
                            Color.Transparent
                        ),
                        center = center,
                        radius = radius
                    ),
                    radius = radius,
                    center = center
                )
            }
        }
}

/** Convenience overload that returns a remembered [MutableInteractionSource] for clickable hosts. */
@Composable
fun rememberNovaInteractionSource(): MutableInteractionSource =
    remember { MutableInteractionSource() }

/**
 * Smoothly animates a numeric percentage readout from its previous displayed value to [targetPercent],
 * seamlessly retargeting mid-animation if data updates.
 */
@Composable
fun AnimatedPercentageText(
    targetPercent: Float?,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    decimals: Int = 1,
    emptyText: String = "—"
) {
    val mode = LocalAnimationMode.current
    val animated by animateFloatAsState(
        targetValue = (targetPercent ?: 0f).coerceIn(0f, 100f),
        animationSpec = if (mode == AnimationMode.OFF) tween(0)
        else tween(
            durationMillis = if (mode == AnimationMode.HIGH) 580 else 380,
            easing = FastOutSlowInEasing
        ),
        label = "animated_pct"
    )
    val text = if (targetPercent == null) {
        emptyText
    } else if (decimals <= 0) {
        "${animated.toInt()}%"
    } else {
        "%.${decimals}f%%".format(animated)
    }
    Text(
        text = text,
        style = style,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

/**
 * Smoothly animates an integer statistic from its previous value to [targetValue].
 */
@Composable
fun AnimatedStatIntText(
    targetValue: Int,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    suffix: String = ""
) {
    val mode = LocalAnimationMode.current
    val animated by animateFloatAsState(
        targetValue = targetValue.toFloat(),
        animationSpec = if (mode == AnimationMode.OFF) tween(0)
        else tween(
            durationMillis = if (mode == AnimationMode.HIGH) 520 else 320,
            easing = FastOutSlowInEasing
        ),
        label = "animated_int"
    )
    Text(
        text = "${animated.toInt()}$suffix",
        style = style,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

/**
 * Gradient progress bar track with smooth fill animation and a one-shot sheen highlight
 * that stops automatically once the fill transition finishes.
 */
@Composable
fun GradientProgressBarTrack(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    secondaryColor: Color? = null,
    trackColor: Color = LocalAttendXColors.current.subtleFill,
    height: Dp = 8.dp
) {
    val mode = LocalAnimationMode.current
    val clampedTarget = progress.coerceIn(0f, 1f)
    val animatedFill by animateFloatAsState(
        targetValue = clampedTarget,
        animationSpec = if (mode == AnimationMode.OFF) tween(0)
        else tween(
            durationMillis = if (mode == AnimationMode.HIGH) 620 else 420,
            easing = FastOutSlowInEasing
        ),
        label = "gradient_progress_fill"
    )
    val sheen = remember { Animatable(if (mode == AnimationMode.OFF) 1f else 0f) }

    LaunchedEffect(clampedTarget, mode) {
        if (mode == AnimationMode.OFF || clampedTarget <= 0.01f) {
            sheen.snapTo(1f)
        } else {
            sheen.snapTo(0f)
            sheen.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = if (mode == AnimationMode.HIGH) 720 else 500,
                    easing = FastOutSlowInEasing
                )
            )
        }
    }

    val endColor = secondaryColor ?: lerpColor(color, AccentPink, 0.32f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(trackColor)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
        ) {
            val fillWidth = size.width * animatedFill.coerceIn(0f, 1f)
            if (fillWidth <= 0.5f) return@Canvas
            val radius = CornerRadius(size.height / 2f, size.height / 2f)
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(color, endColor),
                    startX = 0f,
                    endX = fillWidth
                ),
                size = Size(fillWidth, size.height),
                cornerRadius = radius
            )
            // One-shot sheen highlight; stops cleanly when sheen hits 1f
            val s = sheen.value
            if (mode != AnimationMode.OFF && s in 0.01f..0.99f && fillWidth > 16f) {
                val sheenWidth = (fillWidth * 0.36f).coerceAtLeast(18f)
                val x = -sheenWidth + (fillWidth + sheenWidth) * s
                clipRect(left = 0f, top = 0f, right = fillWidth, bottom = size.height) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = if (mode == AnimationMode.HIGH) 0.42f else 0.25f),
                                Color.Transparent
                            ),
                            startX = x,
                            endX = x + sheenWidth
                        ),
                        topLeft = Offset(x, 0f),
                        size = Size(sheenWidth, size.height),
                        cornerRadius = radius
                    )
                }
            }
        }
    }
}

private fun lerpColor(start: Color, stop: Color, fraction: Float): Color {
    val t = fraction.coerceIn(0f, 1f)
    return Color(
        red = start.red + (stop.red - start.red) * t,
        green = start.green + (stop.green - start.green) * t,
        blue = start.blue + (stop.blue - start.blue) * t,
        alpha = start.alpha + (stop.alpha - start.alpha) * t
    )
}
