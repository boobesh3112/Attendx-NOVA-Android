package com.attendx.nova.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mouse
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.data.AttendXFeedbackEngine
import com.attendx.nova.data.DeviceCapabilities
import com.attendx.nova.data.HapticPattern
import com.attendx.nova.data.SafeTtsPreviewHelper
import com.attendx.nova.data.ShakeAction
import com.attendx.nova.data.ShakeDetectorMath
import com.attendx.nova.model.AppPreferences
import com.attendx.nova.ui.components.AnimatedIconPreviewCard
import com.attendx.nova.ui.components.GlassCard
import com.attendx.nova.ui.components.SettingsInfoBanner
import com.attendx.nova.ui.components.SettingsSectionLabel
import com.attendx.nova.ui.components.SettingsSubpageScaffold
import com.attendx.nova.ui.components.StatusPill
import com.attendx.nova.ui.theme.AccentOption
import com.attendx.nova.ui.theme.AnimationMode
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.MonoNumericStyle
import com.attendx.nova.ui.theme.StatusLeave
import com.attendx.nova.ui.theme.StatusPresent
import com.attendx.nova.ui.theme.ThemeMode
import kotlin.math.sqrt

/**
 * Appearance, Motion, Sound, Haptics, Voice & Shake Gestures subpage (Reference Images 4–7).
 * Never auto-plays audio or speech on open; honors OS reduced motion; omits desktop-only cursor styling.
 */
@Composable
fun SettingsAppearanceScreen(
    themeMode: ThemeMode,
    accentOption: AccentOption,
    animationMode: AnimationMode,
    preferences: AppPreferences,
    onBack: () -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetAccent: (AccentOption) -> Unit,
    onSetAnimationMode: (AnimationMode) -> Unit,
    onUpdatePreferences: (AppPreferences.() -> AppPreferences) -> Unit,
    contentPadding: PaddingValues
) {
    val ext = LocalAttendXColors.current
    val context = LocalContext.current
    val hasVibrator = remember(context) { DeviceCapabilities.hasVibrator(context) }
    val hasAccelerometer = remember(context) { DeviceCapabilities.hasAccelerometer(context) }
    val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val systemAnimScale = remember(context) {
        try {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        } catch (_: Exception) {
            1f
        }
    }
    val osReducedMotion = systemAnimScale <= 0f
    val ttsHelper = remember(context) { SafeTtsPreviewHelper(context) }
    DisposableEffect(ttsHelper) { onDispose { ttsHelper.release() } }

    var feedbackStatus by remember { mutableStateOf<String?>(null) }
    var liveGravityG by remember { mutableFloatStateOf(1f) }
    var calibrating by remember { mutableStateOf(false) }

    // One-shot calibration listener only while user explicitly taps Calibrate
    DisposableEffect(calibrating, hasAccelerometer) {
        if (!calibrating || !hasAccelerometer) return@DisposableEffect onDispose { }
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            ?: return@DisposableEffect onDispose { }
        val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            ?: return@DisposableEffect onDispose { }
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val e = event ?: return
                val ax = e.values.getOrElse(0) { 0f }
                val ay = e.values.getOrElse(1) { 0f }
                val az = e.values.getOrElse(2) { 0f }
                val magG = sqrt(ax * ax + ay * ay + az * az) / ShakeDetectorMath.GRAVITY_MS2
                liveGravityG = magG
                onUpdatePreferences { copy(shakeBaselineOffset = (magG - 1f).coerceIn(-0.5f, 0.5f)) }
                calibrating = false
                feedbackStatus = "Calibrated baseline (${"%.2f".format(magG)}g)."
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(listener) }
    }

    val hapticPattern = HapticPattern.fromId(preferences.hapticPattern)
    val shakeAction = ShakeAction.fromId(preferences.shakeAction)

    SettingsSubpageScaffold(
        title = "Appearance",
        subtitle = "Theme, motion, sound, haptics & gestures",
        onBack = onBack,
        contentPadding = contentPadding,
        testTag = "settings_appearance_screen"
    ) {
        if (feedbackStatus != null) {
            item {
                SettingsInfoBanner(text = feedbackStatus.orEmpty(), tint = ext.accent)
            }
        }

        // Theme Mode & Dynamic Theme
        item {
            SettingsSectionLabel("Theme")
            Spacer(Modifier.height(6.dp))
            GlassCard {
                Text("Theme Mode", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ThemeMode.entries.forEach { mode ->
                        val selected = themeMode == mode
                        val swatchBg = when (mode) {
                            ThemeMode.DARK -> Color(0xFF1A0F2E)
                            ThemeMode.LIGHT -> Color(0xFFF3ECFA)
                            ThemeMode.AMOLED -> Color.Black
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) ext.accent.copy(alpha = 0.2f) else ext.subtleFill)
                                .border(1.5.dp, if (selected) ext.accent else ext.glassBorder, RoundedCornerShape(14.dp))
                                .clickable { onSetThemeMode(mode) }
                                .padding(10.dp)
                                .semantics {
                                    this.selected = selected
                                    contentDescription = "${mode.label} theme"
                                }
                                .testTag("theme_${mode.name.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(28.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(swatchBg)
                                    .border(0.5.dp, ext.glassBorder, RoundedCornerShape(8.dp))
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(mode.label, style = MaterialTheme.typography.labelMedium, color = ext.textPrimary)
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.ColorLens, contentDescription = null, tint = ext.accent, modifier = Modifier.size(20.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Dynamic Theme", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                        Text(
                            if (dynamicSupported) "Follow Android 12+ wallpaper accent colors"
                            else "Unavailable on Android 11 and older",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.textSecondary
                        )
                    }
                    Switch(
                        checked = preferences.dynamicThemeEnabled && dynamicSupported,
                        onCheckedChange = { onUpdatePreferences { copy(dynamicThemeEnabled = it) } },
                        enabled = dynamicSupported,
                        modifier = Modifier.testTag("appearance_dynamic_theme_switch")
                    )
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    "Accent Color • ${if (preferences.dynamicThemeEnabled && dynamicSupported) "Dynamic" else accentOption.label}",
                    style = MaterialTheme.typography.titleSmall,
                    color = ext.textPrimary
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AccentOption.entries.forEach { opt ->
                        val isSelected = accentOption == opt && !(preferences.dynamicThemeEnabled && dynamicSupported)
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(opt.primary)
                                .border(if (isSelected) 2.5.dp else 0.dp, Color.White, RoundedCornerShape(14.dp))
                                .clickable {
                                    onUpdatePreferences { copy(dynamicThemeEnabled = false) }
                                    onSetAccent(opt)
                                }
                                .semantics {
                                    this.selected = isSelected
                                    contentDescription = "${opt.label} accent color"
                                }
                                .testTag("accent_${opt.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }

        // Motion & Animated Icons
        item {
            SettingsSectionLabel("Motion & Icons")
            Spacer(Modifier.height(6.dp))
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Animation, contentDescription = null, tint = ext.accent, modifier = Modifier.size(18.dp))
                        Text("Animation Mode", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                    }
                    if (osReducedMotion) {
                        StatusPill("OS Reduced Motion", StatusLeave)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(AnimationMode.OFF, AnimationMode.BALANCED, AnimationMode.HIGH).forEach { mode ->
                        val selected = animationMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) ext.accentContainer else ext.subtleFill)
                                .border(1.dp, if (selected) ext.accent else ext.glassBorder, RoundedCornerShape(12.dp))
                                .clickable { onSetAnimationMode(mode) }
                                .semantics { this.selected = selected }
                                .testTag("animation_${mode.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(mode.label, style = MaterialTheme.typography.labelLarge, color = if (selected) Color.White else ext.textPrimary)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Animated Icons", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                        Text("Subtle SVG-style icon pulses & badge glow", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                    }
                    Switch(
                        checked = preferences.animatedIconsEnabled,
                        onCheckedChange = { onUpdatePreferences { copy(animatedIconsEnabled = it) } },
                        modifier = Modifier.testTag("appearance_animated_icons_switch")
                    )
                }
                Spacer(Modifier.height(10.dp))
                AnimatedIconPreviewCard(
                    animatedIconsEnabled = preferences.animatedIconsEnabled,
                    animationMode = if (osReducedMotion) AnimationMode.OFF else animationMode
                )
            }
        }

        // Sound Effects
        item {
            SettingsSectionLabel("Sound & Haptics")
            Spacer(Modifier.height(6.dp))
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.VolumeUp, contentDescription = null, tint = ext.accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Sound Effects", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                        Text("Optional chime on explicit triggers only", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                    }
                    Switch(
                        checked = preferences.soundEnabled,
                        onCheckedChange = { onUpdatePreferences { copy(soundEnabled = it) } },
                        modifier = Modifier.testTag("appearance_sound_switch")
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Volume", style = MaterialTheme.typography.labelMedium, color = ext.textSecondary)
                    Text("${(preferences.soundVolume * 100).toInt()}%", style = MonoNumericStyle.copy(fontSize = 12.sp), color = ext.accent)
                }
                Slider(
                    value = preferences.soundVolume,
                    onValueChange = { v -> onUpdatePreferences { copy(soundVolume = v) } },
                    enabled = preferences.soundEnabled
                )
                OutlinedButton(
                    onClick = {
                        val ok = AttendXFeedbackEngine.playChime(preferences.soundVolume)
                        feedbackStatus = if (ok) "Played chime preview." else "Audio chime unavailable on this device."
                    },
                    enabled = preferences.soundEnabled,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Test Chime")
                }

                HorizontalDivider(color = ext.glassBorder.copy(alpha = 0.35f), modifier = Modifier.padding(vertical = 14.dp))

                // Haptics Controller
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Vibration, contentDescription = null, tint = ext.accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Haptic Feedback", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                            StatusPill(
                                text = if (hasVibrator) "Supported" else "Unavailable",
                                color = if (hasVibrator) StatusPresent else StatusLeave
                            )
                        }
                        Text("Android VibrationEffect motor control", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                    }
                    Switch(
                        checked = preferences.hapticsEnabled && hasVibrator,
                        onCheckedChange = { onUpdatePreferences { copy(hapticsEnabled = it) } },
                        enabled = hasVibrator,
                        modifier = Modifier.testTag("appearance_haptics_switch")
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Motor Intensity", style = MaterialTheme.typography.labelMedium, color = ext.textSecondary)
                    Text("${(preferences.hapticIntensity * 100).toInt()}%", style = MonoNumericStyle.copy(fontSize = 12.sp), color = ext.accent)
                }
                Slider(
                    value = preferences.hapticIntensity,
                    onValueChange = { v -> onUpdatePreferences { copy(hapticIntensity = v) } },
                    valueRange = 0.1f..1f,
                    enabled = preferences.hapticsEnabled && hasVibrator
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HapticPattern.entries.forEach { pat ->
                        val active = pat == hapticPattern
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) ext.accent.copy(alpha = 0.18f) else ext.subtleFill)
                                .border(1.dp, if (active) ext.accent else ext.glassBorder, RoundedCornerShape(12.dp))
                                .clickable(enabled = hasVibrator) { onUpdatePreferences { copy(hapticPattern = pat.id) } }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pat.label, style = MaterialTheme.typography.labelLarge, color = ext.textPrimary)
                                Text(pat.description, style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                            }
                            Text(pat.timingLabel, style = MonoNumericStyle.copy(fontSize = 11.sp), color = ext.accent)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        val ok = AttendXFeedbackEngine.triggerHaptic(context, hapticPattern, preferences.hapticIntensity)
                        feedbackStatus = if (ok) "Triggered ${hapticPattern.label} pulse." else "Vibrator hardware unavailable."
                    },
                    enabled = preferences.hapticsEnabled && hasVibrator,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Test Vibration")
                }
            }
        }

        // Voice Alerts (TTS)
        item {
            SettingsSectionLabel("Voice Alerts (Android TTS)")
            Spacer(Modifier.height(6.dp))
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = ext.accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Voice Alerts", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                        Text("Uses device TTS only when manually triggered or enabled", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                    }
                    Switch(
                        checked = preferences.voiceAlertsEnabled,
                        onCheckedChange = { onUpdatePreferences { copy(voiceAlertsEnabled = it) } },
                        modifier = Modifier.testTag("appearance_voice_switch")
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Speech Speed", style = MaterialTheme.typography.labelMedium, color = ext.textSecondary)
                    Text("%.2fx".format(preferences.ttsSpeed), style = MonoNumericStyle.copy(fontSize = 12.sp), color = ext.accent)
                }
                Slider(
                    value = preferences.ttsSpeed,
                    onValueChange = { v -> onUpdatePreferences { copy(ttsSpeed = v) } },
                    valueRange = 0.75f..1.75f,
                    enabled = preferences.voiceAlertsEnabled
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Alert Volume", style = MaterialTheme.typography.labelMedium, color = ext.textSecondary)
                    Text("${(preferences.ttsVolume * 100).toInt()}%", style = MonoNumericStyle.copy(fontSize = 12.sp), color = ext.accent)
                }
                Slider(
                    value = preferences.ttsVolume,
                    onValueChange = { v -> onUpdatePreferences { copy(ttsVolume = v) } },
                    enabled = preferences.voiceAlertsEnabled
                )
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Greeting cue preference", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary, modifier = Modifier.weight(1f))
                    Switch(
                        checked = preferences.ttsGreetingEnabled,
                        onCheckedChange = { onUpdatePreferences { copy(ttsGreetingEnabled = it) } },
                        enabled = preferences.voiceAlertsEnabled
                    )
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        ttsHelper.speak(
                            text = "AttendX Nova voice alert preview.",
                            speed = preferences.ttsSpeed,
                            volume = preferences.ttsVolume
                        ) { _, msg -> feedbackStatus = msg }
                    },
                    enabled = preferences.voiceAlertsEnabled,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.accentContainer, contentColor = Color.White),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Test Voice")
                }
            }
        }

        // Shake Gestures Engine (Opt-In, Lifecycle-Aware)
        item {
            SettingsSectionLabel("Shake Gestures Engine")
            Spacer(Modifier.height(6.dp))
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.ScreenRotation, contentDescription = null, tint = ext.accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Shake Shortcut", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                            StatusPill(
                                text = if (hasAccelerometer) "Sensor Ready" else "No Sensor",
                                color = if (hasAccelerometer) StatusPresent else StatusLeave
                            )
                        }
                        Text("Opt-in & paused automatically in background", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                    }
                    Switch(
                        checked = preferences.shakeGestureEnabled && hasAccelerometer,
                        onCheckedChange = { onUpdatePreferences { copy(shakeGestureEnabled = it) } },
                        enabled = hasAccelerometer,
                        modifier = Modifier.testTag("appearance_shake_switch")
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Sensitivity", style = MaterialTheme.typography.labelMedium, color = ext.textSecondary)
                    Text(
                        "Threshold ${"%.2f".format(ShakeDetectorMath.thresholdGForSensitivity(preferences.shakeSensitivity))}g",
                        style = MonoNumericStyle.copy(fontSize = 11.sp),
                        color = ext.accent
                    )
                }
                Slider(
                    value = preferences.shakeSensitivity,
                    onValueChange = { v -> onUpdatePreferences { copy(shakeSensitivity = v) } },
                    enabled = preferences.shakeGestureEnabled && hasAccelerometer
                )
                Text("Action on Shake", style = MaterialTheme.typography.labelMedium, color = ext.textSecondary)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ShakeAction.entries.forEach { act ->
                        val active = act == shakeAction
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) ext.accentContainer else ext.subtleFill)
                                .border(1.dp, if (active) ext.accent else ext.glassBorder, RoundedCornerShape(12.dp))
                                .clickable(enabled = hasAccelerometer) { onUpdatePreferences { copy(shakeAction = act.id) } }
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(act.label, style = MaterialTheme.typography.labelMedium, color = if (active) Color.White else ext.textPrimary)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { calibrating = true },
                        enabled = hasAccelerometer && !calibrating,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(if (calibrating) "Sampling…" else "Calibrate (${"%.2f".format(liveGravityG)}g)")
                    }
                    OutlinedButton(
                        onClick = {
                            onUpdatePreferences { copy(shakeBaselineOffset = 0f) }
                            liveGravityG = 1f
                            feedbackStatus = "Reset shake baseline to 1.00g."
                        },
                        enabled = hasAccelerometer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Reset calibration", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Honest note regarding desktop custom cursors
        item {
            SettingsInfoBanner(
                icon = Icons.Rounded.Mouse,
                tint = ext.textSecondary,
                text = "Custom desktop cursor styles from the web reference are not supported on touch-first Android devices and are omitted here."
            )
        }
    }
}
