package com.attendx.nova.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.attendx.nova.ui.theme.AnimationMode
import com.attendx.nova.ui.theme.LocalAnimationMode

enum class MascotMood {
    IDLE,
    LOOK_RIGHT,
    HIDE_EYES,
    PEEK
}

/**
 * Native Jetpack Compose Canvas assistant mascot inspired by Reference Images 4 & 5.
 * Gently reacts to form focus (attention toward fields, hands covering eyes on hidden passwords,
 * peeking when password is revealed) without blocking any input field.
 */
@Composable
fun AuthAssistantMascot(
    mood: MascotMood,
    greetingText: String? = "Hello! 👋",
    modifier: Modifier = Modifier,
    size: Dp = 132.dp
) {
    val animMode = LocalAnimationMode.current
    val bobOffset = if (animMode != AnimationMode.OFF) {
        val transition = rememberInfiniteTransition(label = "mascot_bob")
        val y by transition.animateFloat(
            initialValue = -2.5f,
            targetValue = 2.5f,
            animationSpec = infiniteRepeatable(
                animation = tween(2600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bob_y"
        )
        y
    } else 0f

    val eyeShiftX by if (animMode != AnimationMode.OFF) {
        rememberInfiniteTransition(label = "mascot_eyes").animateFloat(
            initialValue = if (mood == MascotMood.LOOK_RIGHT) 3f else 0f,
            targetValue = if (mood == MascotMood.LOOK_RIGHT) 3.8f else 0f,
            animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Reverse),
            label = "eye_x"
        )
    } else rememberStaticFloat(if (mood == MascotMood.LOOK_RIGHT) 3f else 0f)

    Box(
        modifier = modifier
            .size(width = size, height = size * 1.18f)
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF9E57C6), Color(0xFF7036A6))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(22.dp))
            .semantics {
                contentDescription = when (mood) {
                    MascotMood.HIDE_EYES -> "Assistant covering eyes while you type a password"
                    MascotMood.PEEK -> "Assistant peeking because password is visible"
                    MascotMood.LOOK_RIGHT -> "Assistant looking at your form"
                    MascotMood.IDLE -> "AttendX AI Assistant"
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            AnimatedVisibility(
                visible = !greetingText.isNullOrBlank() && mood == MascotMood.IDLE,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White
                ) {
                    Text(
                        text = greetingText.orEmpty(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF3B82F6),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            if (greetingText.isNullOrBlank() || mood != MascotMood.IDLE) {
                Box(modifier = Modifier.size(16.dp))
            }

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .size(size * 0.85f)
            ) {
                val w = this.size.width
                val h = this.size.height
                val cx = w / 2f
                val headCenterY = h * 0.44f + bobOffset

                // Blue pedestal base
                drawOval(
                    color = Color(0xFF2263CE),
                    topLeft = Offset(cx - w * 0.28f, h * 0.72f),
                    size = Size(w * 0.56f, h * 0.22f)
                )
                drawOval(
                    color = Color(0xFF3B82F6),
                    topLeft = Offset(cx - w * 0.28f, h * 0.69f),
                    size = Size(w * 0.56f, h * 0.16f)
                )
                // Neck pin
                drawRoundRect(
                    color = Color(0xFFF5B722),
                    topLeft = Offset(cx - w * 0.06f, headCenterY + h * 0.18f),
                    size = Size(w * 0.12f, h * 0.14f),
                    cornerRadius = CornerRadius(8f, 8f)
                )

                // Ears
                drawCircle(Color(0xFFF0AE17), radius = w * 0.09f, center = Offset(cx - w * 0.30f, headCenterY + h * 0.02f))
                drawCircle(Color(0xFFF0AE17), radius = w * 0.09f, center = Offset(cx + w * 0.30f, headCenterY + h * 0.02f))

                // Yellow rounded head
                drawCircle(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFFFCC935), Color(0xFFF4A919))
                    ),
                    radius = w * 0.30f,
                    center = Offset(cx, headCenterY)
                )

                // Swept dark slate hair matching Images 4 & 5
                val hairPath = Path().apply {
                    moveTo(cx - w * 0.31f, headCenterY - h * 0.04f)
                    cubicTo(
                        cx - w * 0.42f, headCenterY - h * 0.32f,
                        cx - w * 0.18f, headCenterY - h * 0.40f,
                        cx, headCenterY - h * 0.34f
                    )
                    cubicTo(
                        cx + w * 0.20f, headCenterY - h * 0.40f,
                        cx + w * 0.42f, headCenterY - h * 0.30f,
                        cx + w * 0.31f, headCenterY - h * 0.04f
                    )
                    cubicTo(
                        cx + w * 0.16f, headCenterY - h * 0.14f,
                        cx - w * 0.16f, headCenterY - h * 0.14f,
                        cx - w * 0.31f, headCenterY - h * 0.04f
                    )
                    close()
                }
                drawPath(hairPath, color = Color(0xFF23303A))

                // Expressive eyes
                val leftEyeCenter = Offset(cx - w * 0.11f, headCenterY - h * 0.01f)
                val rightEyeCenter = Offset(cx + w * 0.11f, headCenterY - h * 0.01f)
                val eyeRadius = w * 0.095f

                // Left eye
                if (mood == MascotMood.HIDE_EYES) {
                    drawLine(
                        Color(0xFF1F2937),
                        Offset(leftEyeCenter.x - eyeRadius * 0.6f, leftEyeCenter.y),
                        Offset(leftEyeCenter.x + eyeRadius * 0.6f, leftEyeCenter.y),
                        strokeWidth = 3.5f,
                        cap = StrokeCap.Round
                    )
                } else {
                    drawCircle(Color.White, radius = eyeRadius, center = leftEyeCenter)
                    drawCircle(Color(0xFF2563EB), radius = eyeRadius * 0.62f, center = leftEyeCenter + Offset(eyeShiftX, 0f))
                    drawCircle(Color(0xFF0F172A), radius = eyeRadius * 0.32f, center = leftEyeCenter + Offset(eyeShiftX, 0f))
                    drawCircle(Color.White, radius = eyeRadius * 0.18f, center = leftEyeCenter + Offset(eyeShiftX - 2f, -2.5f))
                }

                // Right eye (stays open when peeking!)
                if (mood == MascotMood.HIDE_EYES) {
                    drawLine(
                        Color(0xFF1F2937),
                        Offset(rightEyeCenter.x - eyeRadius * 0.6f, rightEyeCenter.y),
                        Offset(rightEyeCenter.x + eyeRadius * 0.6f, rightEyeCenter.y),
                        strokeWidth = 3.5f,
                        cap = StrokeCap.Round
                    )
                } else {
                    drawCircle(Color.White, radius = eyeRadius, center = rightEyeCenter)
                    drawCircle(Color(0xFF2563EB), radius = eyeRadius * 0.62f, center = rightEyeCenter + Offset(eyeShiftX, 0f))
                    drawCircle(Color(0xFF0F172A), radius = eyeRadius * 0.32f, center = rightEyeCenter + Offset(eyeShiftX, 0f))
                    drawCircle(Color.White, radius = eyeRadius * 0.18f, center = rightEyeCenter + Offset(eyeShiftX - 2f, -2.5f))
                }

                // Playful smile curve
                val smile = Path().apply {
                    moveTo(cx - w * 0.10f, headCenterY + h * 0.11f)
                    quadraticTo(cx + w * 0.02f, headCenterY + h * 0.16f, cx + w * 0.10f, headCenterY + h * 0.09f)
                }
                drawPath(smile, color = Color(0xFF9A5A08), style = Stroke(width = 3f, cap = StrokeCap.Round))

                // Hands raised covering eyes for password privacy cue
                if (mood == MascotMood.HIDE_EYES || mood == MascotMood.PEEK) {
                    val leftHandY = headCenterY - h * 0.05f
                    val rightHandY = if (mood == MascotMood.PEEK) headCenterY + h * 0.06f else headCenterY - h * 0.05f
                    drawRoundRect(
                        color = Color(0xFFF5B722),
                        topLeft = Offset(cx - w * 0.23f, leftHandY),
                        size = Size(w * 0.20f, h * 0.14f),
                        cornerRadius = CornerRadius(12f, 12f)
                    )
                    drawRoundRect(
                        color = Color(0xFFF5B722),
                        topLeft = Offset(cx + w * 0.03f, rightHandY),
                        size = Size(w * 0.20f, h * 0.14f),
                        cornerRadius = CornerRadius(12f, 12f)
                    )
                }
            }

            Text(
                text = "AI Assistant",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White.copy(alpha = 0.88f)
            )
        }
    }
}

@Composable
private fun rememberStaticFloat(value: Float): androidx.compose.runtime.State<Float> =
    androidx.compose.runtime.rememberUpdatedState(value)
