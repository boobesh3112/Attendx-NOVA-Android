package com.attendx.nova.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pattern
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.model.SecuritySetupState
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.MonoNumericStyle
import com.attendx.nova.ui.theme.StatusAbsent
import com.attendx.nova.ui.theme.StatusLeave
import kotlinx.coroutines.delay
import kotlin.math.hypot

/**
 * Tactile masked PIN keypad (4–6 digits) with 48dp+ touch targets and clear TalkBack labels.
 */
@Composable
fun PinKeypadWidget(
    pinValue: String,
    maxLength: Int = 6,
    enabled: Boolean = true,
    errorMessage: String? = null,
    onPinChange: (String) -> Unit,
    onSubmit: () -> Unit,
    submitLabel: String = "Confirm"
) {
    val ext = LocalAttendXColors.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Masked dot display
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(vertical = 6.dp)
                .semantics { contentDescription = "${pinValue.length} digits entered" }
        ) {
            repeat(maxLength) { idx ->
                val filled = idx < pinValue.length
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(if (filled) ext.accent else Color.Transparent)
                        .border(2.dp, if (filled) ext.accent else ext.glassBorder, CircleShape)
                )
            }
        }

        if (!errorMessage.isNullOrBlank()) {
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = StatusAbsent,
                textAlign = TextAlign.Center
            )
        }

        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("CLR", "0", "DEL")
        )
        rows.forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                row.forEach { key ->
                    Surface(
                        onClick = {
                            if (!enabled) return@Surface
                            when (key) {
                                "CLR" -> onPinChange("")
                                "DEL" -> if (pinValue.isNotEmpty()) onPinChange(pinValue.dropLast(1))
                                else -> if (pinValue.length < maxLength) onPinChange(pinValue + key)
                            }
                        },
                        enabled = enabled,
                        shape = CircleShape,
                        color = if (key == "CLR" || key == "DEL") ext.subtleFill else ext.glassSurfaceElevated,
                        border = BorderStroke(1.dp, ext.glassBorder),
                        modifier = Modifier
                            .size(64.dp)
                            .testTag("pin_key_${key.lowercase()}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            when (key) {
                                "DEL" -> Icon(
                                    Icons.AutoMirrored.Rounded.Backspace,
                                    contentDescription = "Delete digit",
                                    tint = ext.textPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                "CLR" -> Text(
                                    text = "C",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = ext.textSecondary
                                )
                                else -> Text(
                                    text = key,
                                    style = MonoNumericStyle.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                                    color = ext.textPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        Button(
            onClick = onSubmit,
            enabled = enabled && pinValue.length >= 4,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ext.accentContainer, contentColor = Color.White),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("pin_submit_button")
        ) {
            Text(submitLabel, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
        }
    }
}

/**
 * Interactive 3x3 Pattern Lock pad supporting both drag drawing and accessible tap selection.
 */
@Composable
fun PatternLockPad(
    selectedNodes: List<Int>,
    onNodesChanged: (List<Int>) -> Unit,
    onPatternFinished: (List<Int>) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalAttendXColors.current
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var dragPos by remember { mutableStateOf<Offset?>(null) }
    val activeDrag = remember { mutableStateListOf<Int>() }

    fun nodeCenter(index: Int, size: IntSize): Offset {
        val col = index % 3
        val row = index / 3
        val stepX = size.width / 3f
        val stepY = size.height / 3f
        return Offset(stepX * (col + 0.5f), stepY * (row + 0.5f))
    }

    fun hitNode(pos: Offset, size: IntSize): Int? {
        val radius = minOf(size.width, size.height) / 6.2f
        for (i in 0..8) {
            val c = nodeCenter(i, size)
            if (hypot(pos.x - c.x, pos.y - c.y) <= radius) return i
        }
        return null
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(236.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(ext.backgroundBottom.copy(alpha = 0.6f))
                .border(1.dp, ext.glassBorder, RoundedCornerShape(22.dp))
                .onSizeChanged { canvasSize = it }
                .pointerInput(canvasSize) {
                    detectDragGestures(
                        onDragStart = { pos ->
                            activeDrag.clear()
                            hitNode(pos, canvasSize)?.let { activeDrag.add(it) }
                            dragPos = pos
                            onNodesChanged(activeDrag.toList())
                        },
                        onDrag = { change, _ ->
                            val pos = change.position
                            dragPos = pos
                            hitNode(pos, canvasSize)?.let { n ->
                                if (n !in activeDrag) {
                                    activeDrag.add(n)
                                    onNodesChanged(activeDrag.toList())
                                }
                            }
                        },
                        onDragEnd = {
                            dragPos = null
                            if (activeDrag.isNotEmpty()) {
                                onPatternFinished(activeDrag.toList())
                            }
                        },
                        onDragCancel = {
                            dragPos = null
                        }
                    )
                }
                .testTag("pattern_lock_pad")
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val sz = IntSize(size.width.toInt(), size.height.toInt())
                // Connecting lines
                for (i in 0 until selectedNodes.size - 1) {
                    drawLine(
                        color = ext.accent,
                        start = nodeCenter(selectedNodes[i], sz),
                        end = nodeCenter(selectedNodes[i + 1], sz),
                        strokeWidth = 6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                val last = selectedNodes.lastOrNull()
                if (last != null && dragPos != null) {
                    drawLine(
                        color = ext.accent.copy(alpha = 0.5f),
                        start = nodeCenter(last, sz),
                        end = dragPos!!,
                        strokeWidth = 4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                // Nodes
                for (i in 0..8) {
                    val center = nodeCenter(i, sz)
                    val active = i in selectedNodes
                    if (active) {
                        drawCircle(ext.accent.copy(alpha = 0.25f), radius = 22.dp.toPx(), center = center)
                    }
                    drawCircle(
                        color = if (active) ext.accent else ext.textSecondary.copy(alpha = 0.45f),
                        radius = if (active) 9.dp.toPx() else 6.dp.toPx(),
                        center = center
                    )
                }
            }
        }

        // Accessible non-drag node selector row for TalkBack / keyboard users
        Text(
            text = "Selected: ${if (selectedNodes.isEmpty()) "None" else selectedNodes.joinToString(" → ") { (it + 1).toString() }}",
            style = MonoNumericStyle.copy(fontSize = 11.sp),
            color = ext.textSecondary
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            (0..8).forEach { idx ->
                val active = idx in selectedNodes
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (active) ext.accentContainer else ext.subtleFill)
                        .border(1.dp, if (active) ext.accent else ext.glassBorder, CircleShape)
                        .clickable {
                            if (idx !in selectedNodes) onNodesChanged(selectedNodes + idx)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${idx + 1}",
                        style = MonoNumericStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = if (active) Color.White else ext.textSecondary
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "Clear pattern",
                tint = ext.textSecondary,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable { onNodesChanged(emptyList()) }
                    .padding(4.dp)
            )
        }
    }
}

/**
 * Returning-user App Lock screen enforcing real PIN / Pattern / BiometricPrompt unlock
 * with lockout countdown before entering the Dashboard.
 */
@Composable
fun AppLockScreen(
    displayName: String,
    securityState: SecuritySetupState,
    biometricAvailable: Boolean,
    onVerifyPin: (String) -> Boolean,
    onVerifyPattern: (List<Int>) -> Boolean,
    onTriggerBiometric: () -> Unit,
    onSignOutKeepData: () -> Unit
) {
    val ext = LocalAttendXColors.current
    var usePattern by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var patternInput by remember { mutableStateOf<List<Int>>(emptyList()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var remainingSec by remember(securityState.lockedUntilMs) {
        mutableIntStateOf(securityState.lockoutRemainingSeconds())
    }
    var showForgotPin by remember { mutableStateOf(false) }

    LaunchedEffect(securityState.lockedUntilMs) {
        while (securityState.isLockedOut()) {
            remainingSec = securityState.lockoutRemainingSeconds()
            if (remainingSec <= 0) break
            delay(1000L)
        }
        remainingSec = 0
    }

    LaunchedEffect(Unit) {
        if (securityState.biometricEnabled && biometricAvailable && !securityState.isLockedOut()) {
            onTriggerBiometric()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(ext.backgroundTop, ext.backgroundBottom, Color(0xFF120624)))
            )
            .testTag("app_lock_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .widthIn(max = 420.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(ext.accent.copy(alpha = 0.2f))
                    .border(1.5.dp, ext.accent.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = ext.accent, modifier = Modifier.size(34.dp))
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Unlock AttendX Nova",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = ext.textPrimary,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "Welcome back, $displayName",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.textSecondary
                )
            }

            if (remainingSec > 0) {
                Text(
                    text = "Too many attempts. Try again in ${remainingSec}s.",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = StatusLeave,
                    textAlign = TextAlign.Center
                )
            }

            GlassCard(modifier = Modifier.fillMaxWidth()) {
                if (usePattern && securityState.patternConfigured) {
                    PatternLockPad(
                        selectedNodes = patternInput,
                        onNodesChanged = { patternInput = it; errorMsg = null },
                        onPatternFinished = { nodes ->
                            if (remainingSec <= 0) {
                                val ok = onVerifyPattern(nodes)
                                if (!ok) {
                                    errorMsg = "Incorrect pattern. Try again."
                                    patternInput = emptyList()
                                }
                            }
                        }
                    )
                } else {
                    PinKeypadWidget(
                        pinValue = pinInput,
                        enabled = remainingSec <= 0,
                        errorMessage = errorMsg,
                        onPinChange = { pinInput = it; errorMsg = null },
                        onSubmit = {
                            val ok = onVerifyPin(pinInput)
                            if (!ok) {
                                errorMsg = "Incorrect PIN. Try again."
                                pinInput = ""
                            }
                        },
                        submitLabel = "Unlock"
                    )
                }
            }

            if (securityState.biometricEnabled && biometricAvailable) {
                OutlinedButton(
                    onClick = onTriggerBiometric,
                    enabled = remainingSec <= 0,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("unlock_biometric_button")
                ) {
                    Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Use Biometrics")
                }
            }

            if (securityState.patternConfigured) {
                TextButton(onClick = { usePattern = !usePattern; errorMsg = null }) {
                    Icon(
                        if (usePattern) Icons.Rounded.Lock else Icons.Rounded.Pattern,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (usePattern) "Use PIN Instead" else "Use Pattern Instead")
                }
            }

            TextButton(onClick = { showForgotPin = true }) {
                Text("Forgot PIN?", color = ext.textSecondary)
            }
        }
    }

    if (showForgotPin) {
        AlertDialog(
            onDismissRequest = { showForgotPin = false },
            title = { Text("Forgot PIN / Recovery") },
            text = {
                Text(
                    "For your security, AttendX Nova cannot bypass your PIN without verified recovery. " +
                        "No cloud recovery service is configured in this build.\n\n" +
                        "You can return to Sign In without deleting your saved attendance data, " +
                        "or clear app storage in Android Settings if you are permanently locked out."
                )
            },
            confirmButton = {
                Button(onClick = { showForgotPin = false; onSignOutKeepData() }) {
                    Text("Switch Account")
                }
            },
            dismissButton = {
                TextButton(onClick = { showForgotPin = false }) { Text("Cancel") }
            }
        )
    }
}
