package com.attendx.nova.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.data.CompanionStyle
import com.attendx.nova.ui.theme.AnimationMode
import com.attendx.nova.ui.theme.LocalAnimatedIconsEnabled
import com.attendx.nova.ui.theme.LocalAnimationMode
import com.attendx.nova.ui.theme.LocalAttendXColors

/** Consistent top header + scrollable body for all Settings subpages. */
@Composable
fun SettingsSubpageScaffold(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
    badge: String? = null,
    badgeColor: Color = LocalAttendXColors.current.accent,
    testTag: String = "settings_subpage",
    trailing: (@Composable () -> Unit)? = null,
    content: LazyListScope.() -> Unit
) {
    val ext = LocalAttendXColors.current
    val animMode = LocalAnimationMode.current
    var visible by remember { mutableStateOf(animMode == AnimationMode.OFF) }
    LaunchedEffect(Unit) { visible = true }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(ext.glassSurface)
                    .border(1.dp, ext.glassBorder, CircleShape)
                    .testTag("${testTag}_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to Settings",
                    tint = ext.textPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = ext.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (trailing != null) {
                trailing()
            } else if (!badge.isNullOrBlank()) {
                StatusPill(text = badge, color = badgeColor)
            }
        }

        AnimatedVisibility(
            visible = visible,
            enter = if (animMode == AnimationMode.OFF) fadeIn(tween(0))
            else fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 18 }
        ) {
            LazyColumn(
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
                content = content
            )
        }
    }
}

@Composable
fun SettingsSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = LocalAttendXColors.current.accent
) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        ),
        color = color,
        modifier = modifier
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .semantics { heading() }
    )
}

@Composable
fun SettingsIconTile(
    icon: ImageVector,
    tint: Color = LocalAttendXColors.current.accent,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(tint.copy(alpha = 0.22f), tint.copy(alpha = 0.08f))
                )
            )
            .border(1.dp, tint.copy(alpha = 0.38f), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(size * 0.48f)
        )
    }
}

/** Hub card matching the dark plum glassmorphic settings hub reference. */
@Composable
fun SettingsHubRowCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color = LocalAttendXColors.current.accent,
    statusText: String? = null,
    statusColor: Color = accent,
    testTag: String,
    onClick: () -> Unit
) {
    val ext = LocalAttendXColors.current
    GlassCard(
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .semantics { contentDescription = "$title. $subtitle${if (statusText != null) ". $statusText" else ""}" }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SettingsIconTile(icon = icon, tint = accent, size = 44.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = ext.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!statusText.isNullOrBlank()) {
                        StatusPill(text = statusText, color = statusColor)
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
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

@Composable
fun SettingsInfoBanner(
    text: String,
    icon: ImageVector = Icons.Rounded.Info,
    tint: Color = LocalAttendXColors.current.accent,
    modifier: Modifier = Modifier
) {
    val ext = LocalAttendXColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(tint.copy(alpha = 0.12f))
            .border(1.dp, tint.copy(alpha = 0.34f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(18.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = ext.textPrimary
        )
    }
}

/** Compact live SVG-style icon-motion preview respecting Animated Icons & AnimationMode settings. */
@Composable
fun AnimatedIconPreviewCard(
    animatedIconsEnabled: Boolean,
    animationMode: AnimationMode
) {
    val ext = LocalAttendXColors.current
    val shouldAnimate = animatedIconsEnabled && animationMode != AnimationMode.OFF
    val phase = if (shouldAnimate) {
        val transition = rememberInfiniteTransition(label = "icon_preview")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(if (animationMode == AnimationMode.HIGH) 1400 else 2400, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "preview_phase"
        )
        value
    } else 0.5f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ext.backgroundBottom.copy(alpha = 0.55f))
            .border(1.dp, ext.glassBorder.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(ext.accent.copy(alpha = 0.14f + (phase * 0.12f))),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = "Icon motion preview",
                tint = ext.accent,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer {
                        if (shouldAnimate) {
                            val s = 0.94f + (phase * 0.14f)
                            scaleX = s
                            scaleY = s
                            rotationZ = (phase - 0.5f) * if (animationMode == AnimationMode.HIGH) 16f else 8f
                        }
                    }
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (shouldAnimate) "Live icon stroke motion active" else "Static icons (motion reduced)",
                style = MaterialTheme.typography.titleSmall,
                color = ext.textPrimary
            )
            Text(
                text = if (shouldAnimate) "Subtle scale & glow synchronized with ${animationMode.label} mode"
                else "All decorative icon pulses are paused",
                style = MaterialTheme.typography.bodySmall,
                color = ext.textSecondary
            )
        }
    }
}

/**
 * Custom geometric SVG-style badge avatar for each AI Companion style (Alex, Aria, Cypher, Dot, None).
 * Used as a crisp native fallback when Live2D/character artwork is not bundled.
 */
@Composable
fun CompanionBadgeAvatar(
    companion: CompanionStyle,
    size: Dp = 52.dp,
    modifier: Modifier = Modifier
) {
    val animMode = LocalAnimationMode.current
    val iconsAnimated = LocalAnimatedIconsEnabled.current
    val primary = Color(companion.accentHex)
    val secondary = Color(companion.secondaryHex)
    val pulse = if (companion.isEnabled && iconsAnimated && animMode != AnimationMode.OFF) {
        val transition = rememberInfiniteTransition(label = "companion_glow_${companion.id}")
        val v by transition.animateFloat(
            initialValue = 0.72f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(2200, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "glow"
        )
        v
    } else 0.85f

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(primary.copy(alpha = 0.28f), secondary.copy(alpha = 0.16f))
                )
            )
            .border(1.5.dp, primary.copy(alpha = 0.55f * pulse), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (!companion.isEnabled) {
            Icon(
                imageVector = Icons.Rounded.Block,
                contentDescription = "Assistant disabled",
                tint = primary,
                modifier = Modifier.size(size * 0.45f)
            )
        } else {
            Canvas(modifier = Modifier.size(size * 0.58f)) {
                val w = this.size.width
                val h = this.size.height
                val stroke = Stroke(width = w * 0.085f, cap = StrokeCap.Round)
                when (companion) {
                    CompanionStyle.ALEX -> {
                        // Crisp orbital visor badge
                        drawCircle(
                            color = primary,
                            radius = w * 0.38f,
                            style = stroke
                        )
                        drawCircle(
                            color = Color.White,
                            radius = w * 0.12f,
                            center = Offset(w * 0.5f, h * 0.5f)
                        )
                        drawLine(
                            color = secondary,
                            start = Offset(w * 0.12f, h * 0.72f),
                            end = Offset(w * 0.88f, h * 0.28f),
                            strokeWidth = w * 0.07f,
                            cap = StrokeCap.Round
                        )
                    }
                    CompanionStyle.ARIA -> {
                        // Layered star / spark silhouette
                        val path = Path().apply {
                            moveTo(w * 0.5f, h * 0.06f)
                            lineTo(w * 0.64f, h * 0.36f)
                            lineTo(w * 0.94f, h * 0.5f)
                            lineTo(w * 0.64f, h * 0.64f)
                            lineTo(w * 0.5f, h * 0.94f)
                            lineTo(w * 0.36f, h * 0.64f)
                            lineTo(w * 0.06f, h * 0.5f)
                            lineTo(w * 0.36f, h * 0.36f)
                            close()
                        }
                        drawPath(path, color = primary.copy(alpha = 0.28f))
                        drawPath(path, color = primary, style = stroke)
                        drawCircle(color = Color.White, radius = w * 0.1f)
                    }
                    CompanionStyle.CYPHER -> {
                        // Geometric hexagon data node
                        val path = Path().apply {
                            moveTo(w * 0.5f, h * 0.06f)
                            lineTo(w * 0.9f, h * 0.28f)
                            lineTo(w * 0.9f, h * 0.72f)
                            lineTo(w * 0.5f, h * 0.94f)
                            lineTo(w * 0.1f, h * 0.72f)
                            lineTo(w * 0.1f, h * 0.28f)
                            close()
                        }
                        drawPath(path, color = primary, style = stroke)
                        drawRoundRect(
                            color = secondary,
                            topLeft = Offset(w * 0.33f, h * 0.35f),
                            size = Size(w * 0.34f, h * 0.30f),
                            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
                        )
                    }
                    CompanionStyle.DOT -> {
                        // Minimal dual-ring pulse dot
                        drawCircle(
                            color = primary.copy(alpha = 0.5f),
                            radius = w * 0.42f,
                            style = Stroke(width = w * 0.065f)
                        )
                        drawCircle(
                            color = primary,
                            radius = w * 0.20f
                        )
                    }
                    CompanionStyle.NONE -> Unit
                }
            }
        }
    }
}
