package com.attendx.nova.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.data.ChatMessageStatus
import com.attendx.nova.data.ChatRole
import com.attendx.nova.data.NovaChatMessage
import com.attendx.nova.data.NovaChatUiState
import com.attendx.nova.ui.theme.AnimationMode
import com.attendx.nova.ui.theme.LocalAnimationMode
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.MonoNumericStyle
import com.attendx.nova.ui.theme.StatusAbsent
import com.attendx.nova.ui.theme.StatusLeave
import com.attendx.nova.ui.theme.StatusPresent
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Floating Nova Chatbot entry point designed to sit above the 5-tab Stitch dock
 * without obstructing attendance marking or navigation controls.
 */
@Composable
fun NovaChatFab(
    isOffline: Boolean,
    backendConfigured: Boolean,
    companion: com.attendx.nova.data.CompanionStyle = com.attendx.nova.data.CompanionStyle.ALEX,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val badgeColor = when {
        isOffline -> StatusLeave
        backendConfigured -> StatusPresent
        else -> StatusLeave
    }
    val fabAccent = Color(companion.accentHex)
    val interactionSource = rememberNovaInteractionSource()
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = CircleShape,
        color = fabAccent,
        shadowElevation = 10.dp,
        border = androidx.compose.foundation.BorderStroke(1.5.dp, Color.White.copy(alpha = 0.28f)),
        modifier = modifier
            .size(54.dp)
            .novaPressFeedback(
                interactionSource = interactionSource,
                pressedScale = 0.92f,
                glowColor = fabAccent,
                playHapticOnPress = true
            )
            .semantics {
                contentDescription = "Open ${companion.displayName} assistant chat"
            }
            .testTag("nova_chat_fab")
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (companion == com.attendx.nova.data.CompanionStyle.DOT) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(3.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                )
            } else {
                Icon(
                    Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 9.dp, end = 9.dp)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(badgeColor)
                    .border(1.5.dp, fabAccent, CircleShape)
            )
        }
    }
}

/**
 * Purple dark-glass Nova Chatbot modal sheet styled after Stitch Designs/ai_companion_chat/screen.png.
 * Shows honest Backend Not Configured / Offline states, explicit privacy consent before sending,
 * typing indicator honoring reduced motion, retry without duplication, and keyboard-safe input.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NovaChatSheet(
    state: NovaChatUiState,
    companion: com.attendx.nova.data.CompanionStyle = com.attendx.nova.data.CompanionStyle.ALEX,
    onAcceptPrivacy: (Boolean) -> Unit,
    onSendMessage: (String) -> Unit,
    onRetryMessage: (String) -> Unit,
    onClearConversation: () -> Unit,
    onMinimize: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalAttendXColors.current
    val animMode = LocalAnimationMode.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(state.messages.size, state.isTyping, state.streamingText.length) {
        val count = state.messages.size + if (state.isTyping || state.streamingText.isNotEmpty()) 1 else 0
        if (count > 0) {
            runCatching { listState.animateScrollToItem(count - 1) }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ext.glassSurfaceElevated,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(ext.glassBorder)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .heightIn(min = 380.dp, max = 640.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    CompanionBadgeAvatar(companion = companion, size = 42.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = if (companion.isEnabled) companion.displayName else "Nova",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = ext.textPrimary
                            )
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            state.isOffline -> StatusLeave
                                            state.backendConfigured -> StatusPresent
                                            else -> StatusLeave
                                        }
                                    )
                            )
                        }
                        Text(
                            text = when {
                                state.isOffline -> "Offline • No connection"
                                state.backendConfigured -> "Gemini AI • ${companion.roleLabel}"
                                else -> "AI not configured"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (state.messages.isNotEmpty()) {
                        IconButton(onClick = onClearConversation) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear chat", tint = ext.textSecondary)
                        }
                    }
                    IconButton(
                        onClick = onMinimize,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(ext.subtleFill)
                            .testTag("nova_minimize_button")
                    ) {
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Minimize Nova chat", tint = ext.textPrimary)
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(ext.subtleFill)
                            .testTag("nova_close_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close Nova chat", tint = ext.textPrimary)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Honest status strip
            val statusStripColor = when {
                state.isOffline -> StatusLeave
                state.backendConfigured -> StatusPresent
                else -> StatusLeave
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(statusStripColor.copy(alpha = 0.14f))
                    .border(1.dp, statusStripColor.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    when {
                        state.isOffline -> Icons.Rounded.CloudOff
                        state.backendConfigured -> Icons.Rounded.AutoAwesome
                        else -> Icons.Rounded.ErrorOutline
                    },
                    contentDescription = null,
                    tint = statusStripColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = when {
                        state.isOffline -> "Offline. Local attendance tools still work; Nova AI needs an internet connection."
                        !state.backendConfigured -> "AI service is not configured in this build."
                        else -> "Powered by Gemini via Firebase AI Logic (protected by App Check—no API key needed)."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.textPrimary
                )
            }

            Spacer(Modifier.height(10.dp))

            // Explicit privacy consent banner (zero auto-attached PII)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ext.backgroundBottom.copy(alpha = 0.55f))
                    .border(1.dp, ext.glassBorder.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                    .clickable { onAcceptPrivacy(!state.privacyAccepted) }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("nova_privacy_consent_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Checkbox(
                    checked = state.privacyAccepted,
                    onCheckedChange = onAcceptPrivacy
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.PrivacyTip, contentDescription = null, tint = ext.accent, modifier = Modifier.size(14.dp))
                        Text("External AI Privacy Notice", style = MaterialTheme.typography.labelMedium, color = ext.textPrimary)
                    }
                    Text(
                        "Student names, rosters & attendance logs are never sent automatically. Only messages you type here are sent to Gemini.",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = ext.textSecondary
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = ext.glassBorder.copy(alpha = 0.35f))

            // Message history / empty / typing
            Box(
                modifier = Modifier
                    .weight(1f, fill = true)
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                if (state.messages.isEmpty() && !state.isTyping) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.Center)
                            .padding(horizontal = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(ext.accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ext.accent, modifier = Modifier.size(26.dp))
                        }
                        Text("Ask Nova Anything", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                        Text(
                            "Acknowledge the privacy notice above, then ask about attendance recovery math, timetable ideas, class announcements, or study planning.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(state.messages, key = { it.id }) { msg ->
                            ChatMessageBubble(
                                message = msg,
                                onRetry = { onRetryMessage(msg.id) }
                            )
                        }
                        if (state.streamingText.isNotEmpty()) {
                            item(key = "streaming_assistant_bubble") {
                                ChatMessageBubble(
                                    message = NovaChatMessage(
                                        id = "streaming",
                                        role = ChatRole.ASSISTANT,
                                        text = state.streamingText,
                                        status = ChatMessageStatus.SENDING
                                    ),
                                    onRetry = {}
                                )
                            }
                        } else if (state.isTyping) {
                            item(key = "typing_indicator") {
                                TypingIndicatorBubble(animate = animMode != AnimationMode.OFF)
                            }
                        }
                    }
                }
            }

            // Inline error banner
            AnimatedVisibility(
                visible = state.bannerError != null,
                enter = fadeIn(tween(if (animMode == AnimationMode.OFF) 0 else 160)),
                exit = fadeOut(tween(if (animMode == AnimationMode.OFF) 0 else 140))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(StatusAbsent.copy(alpha = 0.14f))
                        .border(1.dp, StatusAbsent.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = state.bannerError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusAbsent,
                        modifier = Modifier.weight(1f)
                    )
                    state.pendingRetryMessageId?.let { id ->
                        TextButton(onClick = { onRetryMessage(id) }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(" Retry")
                        }
                    }
                }
            }

            // Input bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Ask Nova about attendance…", color = ext.textSecondary) },
                    singleLine = false,
                    maxLines = 3,
                    shape = RoundedCornerShape(22.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ext.accent,
                        unfocusedBorderColor = ext.glassBorder,
                        focusedContainerColor = ext.backgroundBottom.copy(alpha = 0.65f),
                        unfocusedContainerColor = ext.backgroundBottom.copy(alpha = 0.55f),
                        focusedTextColor = ext.textPrimary,
                        unfocusedTextColor = ext.textPrimary
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (inputText.isNotBlank() && !state.isTyping) {
                                val text = inputText
                                inputText = ""
                                onSendMessage(text)
                            }
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("nova_chat_input")
                )
                Surface(
                    onClick = {
                        if (inputText.isNotBlank() && !state.isTyping) {
                            val text = inputText
                            inputText = ""
                            onSendMessage(text)
                        }
                    },
                    enabled = inputText.isNotBlank() && !state.isTyping,
                    shape = RoundedCornerShape(16.dp),
                    color = if (inputText.isNotBlank() && !state.isTyping) ext.accentContainer else ext.subtleFill,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("nova_send_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send message",
                            tint = if (inputText.isNotBlank() && !state.isTyping) Color.White else ext.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: NovaChatMessage,
    onRetry: () -> Unit
) {
    val ext = LocalAttendXColors.current
    val isUser = message.role == ChatRole.USER
    val timeText = remember(message.timestampMs) {
        Instant.ofEpochMilli(message.timestampMs)
            .atZone(ZoneId.systemDefault())
            .toLocalTime()
            .format(DateTimeFormatter.ofPattern("HH:mm"))
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Box(
            modifier = Modifier
                .clip(
                    RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (isUser) 18.dp else 6.dp,
                        bottomEnd = if (isUser) 6.dp else 18.dp
                    )
                )
                .background(if (isUser) ext.accentContainer else ext.subtleFill)
                .border(
                    width = 1.dp,
                    color = if (message.status == ChatMessageStatus.FAILED) StatusAbsent.copy(alpha = 0.6f)
                    else if (isUser) Color.Transparent else ext.glassBorder,
                    shape = RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (isUser) 18.dp else 6.dp,
                        bottomEnd = if (isUser) 6.dp else 18.dp
                    )
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isUser) Color.White else ext.textPrimary
            )
        }
        Spacer(Modifier.height(3.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(timeText, style = MonoNumericStyle.copy(fontSize = 10.sp), color = ext.textSecondary)
            if (message.status == ChatMessageStatus.FAILED && message.retryable) {
                Text(
                    text = "Failed • Retry",
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusAbsent,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onRetry)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun TypingIndicatorBubble(animate: Boolean) {
    val ext = LocalAttendXColors.current
    val alphas = if (animate) {
        val transition = rememberInfiniteTransition(label = "nova_typing")
        listOf(0, 180, 360).map { delayMs ->
            val v by transition.animateFloat(
                initialValue = 0.3f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 600, delayMillis = delayMs, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "dot_$delayMs"
            )
            v
        }
    } else listOf(0.8f, 0.8f, 0.8f)

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(ext.subtleFill)
            .border(1.dp, ext.glassBorder, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            alphas.forEach { a ->
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .alpha(a)
                        .clip(CircleShape)
                        .background(ext.accent)
                )
            }
        }
    }
}
