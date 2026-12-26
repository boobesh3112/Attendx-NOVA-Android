package com.attendx.nova.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.data.NavigationHelper
import com.attendx.nova.model.AppDestination
import com.attendx.nova.model.SecondaryRoute
import androidx.compose.ui.graphics.graphicsLayer
import com.attendx.nova.ui.theme.AccentPink
import com.attendx.nova.ui.theme.AnimationMode
import com.attendx.nova.ui.theme.LocalAnimationMode
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.MonoNumericStyle

@Composable
fun AttendXBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val ext = LocalAttendXColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ext.backgroundTop, ext.backgroundBottom, ext.backgroundBottom)
                )
            )
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ext.backgroundGlow, Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.08f),
                        radius = size.width * 0.75f
                    ),
                    center = Offset(size.width * 0.85f, size.height * 0.08f),
                    radius = size.width * 0.75f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ext.accent.copy(alpha = if (ext.isDark) 0.14f else 0.08f), Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.55f),
                        radius = size.width * 0.65f
                    ),
                    center = Offset(size.width * 0.12f, size.height * 0.55f),
                    radius = size.width * 0.65f
                )
            },
        content = content
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    borderColor: Color = LocalAttendXColors.current.glassBorder,
    containerColor: Color = LocalAttendXColors.current.glassSurface,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = if (onClick != null) rememberNovaInteractionSource() else null
    val baseModifier = modifier
        .then(
            if (interactionSource != null) {
                Modifier.novaPressFeedback(
                    interactionSource = interactionSource,
                    pressedScale = 0.975f,
                    playHapticOnPress = true
                )
            } else Modifier
        )
        .clip(shape)
        .background(containerColor, shape)
        .border(1.dp, borderColor, shape)
        .then(
            if (onClick != null && interactionSource != null) {
                Modifier.clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    onClick = onClick
                )
            } else Modifier
        )
        .padding(contentPadding)
    Column(modifier = baseModifier, content = content)
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    leadingDot: Boolean = false,
    icon: ImageVector? = null
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.38f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (leadingDot) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(13.dp)
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun MetricTile(
    label: String,
    value: String,
    subtitle: String? = null,
    accentColor: Color = LocalAttendXColors.current.accent,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val ext = LocalAttendXColors.current
    GlassCard(
        modifier = modifier,
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(14.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = ext.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = value,
            style = MonoNumericStyle.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold),
            color = ext.textPrimary,
            maxLines = 1
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = ext.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PrimaryPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    containerColor: Color = LocalAttendXColors.current.accentContainer,
    contentColor: Color = Color.White
) {
    val interactionSource = rememberNovaInteractionSource()
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = containerColor.copy(alpha = 0.35f),
            disabledContentColor = contentColor.copy(alpha = 0.6f)
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        modifier = modifier
            .height(48.dp)
            .novaPressFeedback(
                interactionSource = interactionSource,
                enabled = enabled,
                pressedScale = 0.955f,
                glowColor = containerColor,
                playHapticOnPress = true
            )
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@Composable
fun ProgressBarTrack(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    trackColor: Color = LocalAttendXColors.current.subtleFill,
    height: Dp = 8.dp
) {
    GradientProgressBarTrack(
        progress = progress,
        color = color,
        modifier = modifier,
        trackColor = trackColor,
        height = height
    )
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalAttendXColors.current
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(ext.accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = ext.accent,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = ext.textPrimary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = ext.textSecondary
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(16.dp))
                PrimaryPillButton(text = actionLabel, onClick = onAction)
            }
        }
    }
}

@Composable
fun AttendXBottomDock(
    selectedTab: AppDestination,
    secondaryRoute: SecondaryRoute = SecondaryRoute.NONE,
    onSelect: (AppDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalAttendXColors.current
    val animMode = LocalAnimationMode.current
    val duration = when (animMode) {
        AnimationMode.OFF -> 0
        AnimationMode.BALANCED -> 180
        AnimationMode.HIGH -> 240
    }
    val entries = AppDestination.entries
    val selectedIndex = entries.indexOfFirst { dest ->
        when (dest) {
            AppDestination.MORE -> NavigationHelper.isMoreDestinationHighlighted(selectedTab, secondaryRoute)
            AppDestination.SETTINGS -> NavigationHelper.isSettingsDestinationHighlighted(selectedTab, secondaryRoute)
            else -> secondaryRoute == SecondaryRoute.NONE && dest == selectedTab
        }
    }.coerceAtLeast(0)

    val pillShape = RoundedCornerShape(30.dp)
    val dockSurfaceBrush = if (ext.isDark) {
        Brush.verticalGradient(
            colors = listOf(
                ext.dockSurface.copy(alpha = 0.88f),
                ext.backgroundBottom.copy(alpha = 0.94f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                ext.dockSurface.copy(alpha = 0.95f),
                ext.glassSurfaceElevated.copy(alpha = 0.92f)
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (ext.isDark) 0.22f else 0.65f),
                            ext.accent.copy(alpha = if (ext.isDark) 0.36f else 0.22f),
                            ext.glassBorder
                        )
                    ),
                    shape = pillShape
                ),
            shape = pillShape,
            color = Color.Transparent,
            shadowElevation = if (ext.isDark) 16.dp else 10.dp,
            tonalElevation = 0.dp
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(dockSurfaceBrush, pillShape)
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                val slotWidth = maxWidth / entries.size.coerceAtLeast(1)
                val targetOffset = slotWidth * selectedIndex
                val indicatorOffset by animateDpAsState(
                    targetValue = targetOffset,
                    animationSpec = when (animMode) {
                        AnimationMode.OFF -> tween(0)
                        AnimationMode.BALANCED -> spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMedium)
                        AnimationMode.HIGH -> spring(dampingRatio = 0.78f, stiffness = 420f)
                    },
                    label = "dock_sliding_pill"
                )

                // Sliding violet-to-pink gradient highlight capsule
                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(slotWidth)
                        .height(54.dp)
                        .padding(horizontal = 2.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    ext.accentContainer.copy(alpha = if (ext.isDark) 0.94f else 0.92f),
                                    AccentPink.copy(alpha = if (ext.isDark) 0.78f else 0.82f)
                                )
                            )
                        )
                        .border(
                            1.dp,
                            Color.White.copy(alpha = 0.24f),
                            RoundedCornerShape(22.dp)
                        )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    entries.forEachIndexed { idx, dest ->
                        val isSelected = idx == selectedIndex
                        val interactionSource = rememberNovaInteractionSource()
                        val fg by animateColorAsState(
                            targetValue = if (isSelected) Color.White else ext.textSecondary,
                            animationSpec = tween(duration),
                            label = "dock_fg_${dest.name}"
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = when {
                                animMode == AnimationMode.OFF -> 1f
                                isSelected && animMode == AnimationMode.HIGH -> 1.12f
                                isSelected -> 1.06f
                                else -> 1f
                            },
                            animationSpec = if (animMode == AnimationMode.OFF) tween(0)
                            else spring(dampingRatio = 0.68f, stiffness = 460f),
                            label = "dock_scale_${dest.name}"
                        )
                        val iconLift by animateDpAsState(
                            targetValue = if (isSelected && animMode != AnimationMode.OFF) (-1.5).dp else 0.dp,
                            animationSpec = if (animMode == AnimationMode.OFF) tween(0)
                            else spring(dampingRatio = 0.72f, stiffness = 460f),
                            label = "dock_lift_${dest.name}"
                        )
                        val labelAlpha by animateFloatAsState(
                            targetValue = if (isSelected) 1f else 0.78f,
                            animationSpec = tween(duration),
                            label = "dock_label_alpha_${dest.name}"
                        )
                        val icon = when (dest) {
                            AppDestination.HOME -> if (isSelected) Icons.Rounded.Home else Icons.Outlined.Home
                            AppDestination.MARK -> if (isSelected) Icons.Rounded.CheckBox else Icons.Outlined.CheckBox
                            AppDestination.SCHEDULE -> if (isSelected) Icons.Rounded.CalendarMonth else Icons.Outlined.CalendarMonth
                            AppDestination.MORE -> if (isSelected) Icons.Rounded.GridView else Icons.Outlined.GridView
                            AppDestination.SETTINGS -> if (isSelected) Icons.Rounded.Settings else Icons.Outlined.Settings
                        }
                        val cdText = if (dest == AppDestination.MORE) {
                            "More. Open Students, Faculty, and Reports"
                        } else {
                            dest.label
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .novaPressFeedback(
                                    interactionSource = interactionSource,
                                    pressedScale = 0.92f,
                                    glowColor = AccentPink,
                                    playHapticOnPress = true
                                )
                                .clip(RoundedCornerShape(22.dp))
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    onClick = { onSelect(dest) }
                                )
                                .semantics {
                                    contentDescription = cdText
                                    this.selected = isSelected
                                }
                                .testTag("nav_${dest.name.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = fg,
                                modifier = Modifier
                                    .size(21.dp)
                                    .offset(y = iconLift)
                                    .scale(iconScale)
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = dest.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = fg,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.graphicsLayer { alpha = labelAlpha }
                            )
                        }
                    }
                }
            }
        }
    }
}
