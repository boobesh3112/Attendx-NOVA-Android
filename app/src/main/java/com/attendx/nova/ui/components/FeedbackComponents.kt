package com.attendx.nova.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.launch
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.attendx.nova.ui.theme.AccentPink
import com.attendx.nova.ui.theme.AnimationMode
import com.attendx.nova.ui.theme.LocalAnimationMode
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.StatusAbsent
import com.attendx.nova.ui.theme.StatusInfo
import com.attendx.nova.ui.theme.StatusLeave
import com.attendx.nova.ui.theme.StatusPresent

/** Consistent visual token bundle for any notification severity. */
data class FeedbackStyle(
    val accent: Color,
    val icon: ImageVector,
    val label: String,
    val containerTint: Color
)

@Composable
fun feedbackStyleFor(severity: FeedbackSeverity): FeedbackStyle {
    val ext = LocalAttendXColors.current
    return when (severity) {
        FeedbackSeverity.SUCCESS -> FeedbackStyle(
            accent = StatusPresent,
            icon = Icons.Rounded.CheckCircle,
            label = "Success",
            containerTint = StatusPresent.copy(alpha = if (ext.isDark) 0.16f else 0.12f)
        )
        FeedbackSeverity.ERROR -> FeedbackStyle(
            accent = StatusAbsent,
            icon = Icons.Rounded.ErrorOutline,
            label = "Error",
            containerTint = StatusAbsent.copy(alpha = if (ext.isDark) 0.18f else 0.12f)
        )
        FeedbackSeverity.WARNING -> FeedbackStyle(
            accent = StatusLeave,
            icon = Icons.Rounded.WarningAmber,
            label = "Warning",
            containerTint = StatusLeave.copy(alpha = if (ext.isDark) 0.16f else 0.12f)
        )
        FeedbackSeverity.INFO -> FeedbackStyle(
            accent = StatusInfo,
            icon = Icons.Rounded.Info,
            label = "Information",
            containerTint = ext.accent.copy(alpha = if (ext.isDark) 0.16f else 0.12f)
        )
    }
}

/**
 * Reusable top-anchored glassmorphic Toast host.
 * Always positioned below status bars & display cutouts so it never overlaps the
 * bottom dock, keyboard, primary bottom buttons, or the Nova chat bubble.
 */
@Composable
fun AttendXToastHost(
    message: FeedbackMessage?,
    onAction: (FeedbackActionType) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val animMode = MotionPolicy.resolveEffectiveMode(LocalAnimationMode.current, rememberSystemAnimatorScale())
    val visible = message != null && message.presentation == FeedbackPresentation.TOAST

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.displayCutout)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = when (animMode) {
                AnimationMode.OFF -> fadeIn(tween(0))
                AnimationMode.BALANCED -> fadeIn(tween(180)) + slideInVertically(tween(200)) { -it / 2 }
                AnimationMode.HIGH -> fadeIn(tween(220)) + slideInVertically(
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 460f),
                    initialOffsetY = { -it }
                )
            },
            exit = when (animMode) {
                AnimationMode.OFF -> fadeOut(tween(0))
                else -> fadeOut(tween(160)) + slideOutVertically(tween(180)) { -it / 2 }
            }
        ) {
            if (message != null) {
                AnimatedContent(
                    targetState = message,
                    transitionSpec = {
                        if (animMode == AnimationMode.OFF) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        else fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                    },
                    label = "attendx_toast_swap"
                ) { active ->
                    AttendXToastCard(
                        message = active,
                        onAction = { onAction(active.actionType) },
                        onDismiss = onDismiss
                    )
                }
            }
        }
    }
}

@Composable
fun AttendXToastCard(
    message: FeedbackMessage,
    onAction: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalAttendXColors.current
    val style = feedbackStyleFor(message.severity)
    val surfaceColor = if (ext.isDark) Color(0xEE22123B) else ext.glassSurfaceElevated.copy(alpha = 0.96f)
    val liveMode = if (message.severity == FeedbackSeverity.ERROR) {
        LiveRegionMode.Assertive
    } else {
        LiveRegionMode.Polite
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = surfaceColor,
        border = BorderStroke(1.dp, style.accent.copy(alpha = 0.55f)),
        shadowElevation = 12.dp,
        modifier = modifier
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .shadow(14.dp, RoundedCornerShape(18.dp), ambientColor = style.accent.copy(alpha = 0.25f))
            .testTag("attendx_toast_${message.severity.name.lowercase()}")
            .semantics {
                liveRegion = liveMode
                contentDescription = "${style.label}: ${message.text}"
            }
    ) {
        Row(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        listOf(style.containerTint, Color.Transparent)
                    )
                )
                .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(style.accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = style.icon,
                    contentDescription = style.label,
                    tint = style.accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = ext.textPrimary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (message.hasAction) {
                TextButton(
                    onClick = onAction,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("attendx_toast_action")
                ) {
                    Text(
                        text = message.actionLabel.orEmpty(),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = style.accent
                    )
                }
            }
            if (message.dismissible) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("attendx_toast_dismiss")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss notification",
                        tint = ext.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                Spacer(Modifier.width(6.dp))
            }
        }
    }
}

/**
 * Reusable glassmorphic Snackbar host positioned cleanly above the bottom dock and keyboard.
 */
@Composable
fun AttendXSnackbarHost(
    message: FeedbackMessage?,
    onAction: (FeedbackActionType) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val animMode = MotionPolicy.resolveEffectiveMode(LocalAnimationMode.current, rememberSystemAnimatorScale())
    val visible = message != null && message.presentation == FeedbackPresentation.SNACKBAR

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = when (animMode) {
                AnimationMode.OFF -> fadeIn(tween(0))
                AnimationMode.BALANCED -> fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 2 }
                AnimationMode.HIGH -> fadeIn(tween(220)) + slideInVertically(
                    animationSpec = spring(dampingRatio = 0.8f, stiffness = 430f),
                    initialOffsetY = { it }
                )
            },
            exit = when (animMode) {
                AnimationMode.OFF -> fadeOut(tween(0))
                else -> fadeOut(tween(150)) + slideOutVertically(tween(180)) { it / 2 }
            }
        ) {
            if (message != null) {
                AttendXSnackbarCard(
                    message = message,
                    onAction = { onAction(message.actionType) },
                    onDismiss = onDismiss
                )
            }
        }
    }
}

@Composable
fun AttendXSnackbarCard(
    message: FeedbackMessage,
    onAction: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalAttendXColors.current
    val style = feedbackStyleFor(message.severity)
    val surfaceColor = if (ext.isDark) Color(0xF0251242) else ext.glassSurfaceElevated.copy(alpha = 0.98f)
    val liveMode = if (message.severity == FeedbackSeverity.ERROR) {
        LiveRegionMode.Assertive
    } else {
        LiveRegionMode.Polite
    }
    val actionInteraction = rememberNovaInteractionSource()

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = surfaceColor,
        border = BorderStroke(1.dp, style.accent.copy(alpha = 0.52f)),
        shadowElevation = 14.dp,
        modifier = modifier
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .testTag("attendx_snackbar_${message.severity.name.lowercase()}")
            .semantics {
                liveRegion = liveMode
                contentDescription = "${style.label}: ${message.text}"
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(style.containerTint, Color.Transparent)
                    )
                )
                .padding(start = 0.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left vertical accent indicator
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                    .background(style.accent)
            )
            Spacer(Modifier.width(10.dp))
            Icon(
                imageVector = style.icon,
                contentDescription = style.label,
                tint = style.accent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = ext.textPrimary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (message.hasAction) {
                Spacer(Modifier.width(6.dp))
                Surface(
                    onClick = onAction,
                    interactionSource = actionInteraction,
                    shape = RoundedCornerShape(12.dp),
                    color = style.accent.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, style.accent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .novaPressFeedback(
                            interactionSource = actionInteraction,
                            pressedScale = 0.94f,
                            glowColor = style.accent,
                            playHapticOnPress = true
                        )
                        .heightIn(min = 48.dp)
                        .testTag("attendx_snackbar_action")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Text(
                            text = message.actionLabel.orEmpty(),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = style.accent,
                            maxLines = 1
                        )
                    }
                }
            }
            if (message.dismissible) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("attendx_snackbar_dismiss")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss message",
                        tint = ext.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/**
 * Reusable inline screen banner placed near the top of a screen below its header.
 * Supports smooth expand/collapse animation, restrained severity accent, optional action,
 * and optional session-level dismiss.
 */
@Composable
fun AttendXBanner(
    visible: Boolean,
    message: String,
    severity: FeedbackSeverity,
    modifier: Modifier = Modifier,
    title: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null,
    testTag: String = "attendx_banner"
) {
    val ext = LocalAttendXColors.current
    val animMode = MotionPolicy.resolveEffectiveMode(LocalAnimationMode.current, rememberSystemAnimatorScale())
    val style = feedbackStyleFor(severity)

    AnimatedVisibility(
        visible = visible,
        enter = when (animMode) {
            AnimationMode.OFF -> fadeIn(tween(0))
            else -> fadeIn(tween(220)) + expandVertically(tween(240, easing = FastOutSlowInEasing))
        },
        exit = when (animMode) {
            AnimationMode.OFF -> fadeOut(tween(0))
            else -> fadeOut(tween(180)) + shrinkVertically(tween(200, easing = FastOutSlowInEasing))
        },
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = style.containerTint,
            border = BorderStroke(1.dp, style.accent.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
                .semantics {
                    liveRegion = if (severity == FeedbackSeverity.ERROR) LiveRegionMode.Assertive else LiveRegionMode.Polite
                    contentDescription = "${style.label}: ${title?.let { "$it. " }.orEmpty()}$message"
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = style.icon,
                        contentDescription = style.label,
                        tint = style.accent,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(19.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (!title.isNullOrBlank()) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = ext.textPrimary
                            )
                        }
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textPrimary.copy(alpha = 0.92f)
                        )
                    }
                    if (onDismiss != null) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("${testTag}_dismiss")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss banner",
                                tint = ext.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                if (!actionLabel.isNullOrBlank() && onAction != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = onAction,
                            modifier = Modifier.testTag("${testTag}_action")
                        ) {
                            Text(
                                text = actionLabel,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = style.accent
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Reusable inline field validation error row with icon, red/pink readable accent,
 * smooth fade + expand animation, and screen-reader semantics.
 */
@Composable
fun AttendXInlineError(
    errorText: String?,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val animMode = MotionPolicy.resolveEffectiveMode(LocalAnimationMode.current, rememberSystemAnimatorScale())
    val visible = !errorText.isNullOrBlank()

    AnimatedVisibility(
        visible = visible,
        enter = when (animMode) {
            AnimationMode.OFF -> fadeIn(tween(0))
            else -> fadeIn(tween(180)) + expandVertically(tween(200, easing = FastOutSlowInEasing))
        },
        exit = when (animMode) {
            AnimationMode.OFF -> fadeOut(tween(0))
            else -> fadeOut(tween(140)) + shrinkVertically(tween(160, easing = FastOutSlowInEasing))
        },
        modifier = modifier
    ) {
        if (!errorText.isNullOrBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, start = 2.dp)
                    .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
                    .semantics {
                        liveRegion = LiveRegionMode.Polite
                        contentDescription = "Validation error: $errorText"
                    }
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = StatusAbsent,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = errorText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = StatusAbsent
                )
            }
        }
    }
}

/** Helper modifier that associates a field's validation error message directly for TalkBack. */
fun Modifier.fieldValidationSemantics(errorText: String?): Modifier =
    if (!errorText.isNullOrBlank()) {
        this.semantics { error(errorText) }
    } else {
        this
    }

/**
 * Reusable centered glassmorphic modal confirmation/info dialog with restrained fade+scale
 * animation, scrollable body for small screens/large text, explicit destructive styling,
 * and configurable back/outside-tap protection for critical decisions.
 */
@Composable
fun AttendXModalDialog(
    title: String,
    severity: FeedbackSeverity = FeedbackSeverity.INFO,
    onDismiss: () -> Unit,
    confirmLabel: String,
    onConfirm: () -> Unit,
    dismissLabel: String = "Cancel",
    onDismissAction: (() -> Unit)? = onDismiss,
    dismissEnabled: Boolean = true,
    confirmEnabled: Boolean = true,
    isDestructive: Boolean = severity == FeedbackSeverity.ERROR,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = !isDestructive,
    secondaryLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    testTag: String = "attendx_modal_dialog",
    content: @Composable ColumnScope.() -> Unit
) {
    val ext = LocalAttendXColors.current
    val animMode = MotionPolicy.resolveEffectiveMode(LocalAnimationMode.current, rememberSystemAnimatorScale())
    val style = feedbackStyleFor(severity)
    val confirmBg = if (isDestructive) StatusAbsent else ext.accentContainer
    val confirmFg = Color.White
    val surfaceColor = if (ext.isDark) Color(0xFA1F1038) else ext.glassSurfaceElevated
    val scrimAlphaTarget = if (ext.isDark) 0.56f else 0.38f

    val enterAlpha = remember { Animatable(if (animMode == AnimationMode.OFF) 1f else 0f) }
    val enterScale = remember { Animatable(if (animMode == AnimationMode.OFF) 1f else 0.94f) }
    LaunchedEffect(animMode) {
        if (animMode == AnimationMode.OFF) {
            enterAlpha.snapTo(1f)
            enterScale.snapTo(1f)
        } else {
            val dur = if (animMode == AnimationMode.HIGH) 220 else 170
            launch { enterAlpha.animateTo(1f, tween(dur, easing = FastOutSlowInEasing)) }
            launch {
                if (animMode == AnimationMode.HIGH) {
                    enterScale.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 460f))
                } else {
                    enterScale.animateTo(1f, tween(dur, easing = FastOutSlowInEasing))
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = dismissOnBackPress,
            dismissOnClickOutside = dismissOnClickOutside,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = scrimAlphaTarget * enterAlpha.value))
                .padding(horizontal = 22.dp, vertical = 28.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = surfaceColor,
                border = BorderStroke(
                    1.dp,
                    Brush.linearGradient(
                        listOf(style.accent.copy(alpha = 0.55f), ext.glassBorder)
                    )
                ),
                shadowElevation = 20.dp,
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = enterAlpha.value
                        scaleX = enterScale.value
                        scaleY = enterScale.value
                    }
                    .testTag(testTag)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(style.accent.copy(alpha = 0.16f))
                                .border(1.dp, style.accent.copy(alpha = 0.38f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = style.icon,
                                contentDescription = style.label,
                                tint = style.accent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = ext.textPrimary,
                            modifier = Modifier
                                .weight(1f)
                                .semantics { heading() }
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        content = content
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!secondaryLabel.isNullOrBlank() && onSecondaryAction != null) {
                            TextButton(
                                onClick = onSecondaryAction,
                                modifier = Modifier.testTag("${testTag}_secondary")
                            ) {
                                Text(secondaryLabel, color = ext.accent)
                            }
                        }
                        if (onDismissAction != null) {
                            TextButton(
                                onClick = onDismissAction,
                                enabled = dismissEnabled,
                                modifier = Modifier.testTag("${testTag}_cancel")
                            ) {
                                Text(
                                    dismissLabel,
                                    color = if (dismissEnabled) ext.textSecondary else ext.textSecondary.copy(alpha = 0.45f)
                                )
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        val confirmInteraction = rememberNovaInteractionSource()
                        Button(
                            onClick = onConfirm,
                            enabled = confirmEnabled,
                            interactionSource = confirmInteraction,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = confirmBg,
                                contentColor = confirmFg
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .novaPressFeedback(
                                    interactionSource = confirmInteraction,
                                    enabled = confirmEnabled,
                                    pressedScale = 0.96f,
                                    glowColor = if (isDestructive) StatusAbsent else AccentPink,
                                    playHapticOnPress = true
                                )
                                .testTag("${testTag}_confirm")
                        ) {
                            Text(
                                text = confirmLabel,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
        }
    }
}
