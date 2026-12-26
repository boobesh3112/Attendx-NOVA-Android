package com.attendx.nova.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.biometrics.BiometricManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.Locale

enum class BiometricHardwareStatus(val label: String, val detail: String) {
    READY(
        label = "Ready",
        detail = "Biometric unlock is supported and enrolled on this device. Your app PIN remains the fallback."
    ),
    NOT_ENROLLED(
        label = "Not Enrolled",
        detail = "Biometric hardware is available, but no fingerprint or face is enrolled yet. You can continue using your app PIN and enable biometrics later in Security settings."
    ),
    UNSUPPORTED(
        label = "Unavailable",
        detail = "Biometrics aren’t available on this device. You can continue using your app PIN."
    ),
    UNKNOWN(
        label = "Unavailable",
        detail = "Biometrics aren’t available on this device. You can continue using your app PIN."
    )
}

data class AppVersionInfo(
    val versionName: String,
    val versionCode: Long
)

object DeviceCapabilities {

    fun hasAccelerometer(context: Context): Boolean {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return false
        return sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
    }

    fun hasVibrator(context: Context): Boolean = getVibrator(context)?.hasVibrator() == true

    fun notificationState(context: Context, userEnabled: Boolean): NotificationCapabilityState {
        val sysEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        val needsPerm = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        val permGranted = !needsPerm || ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        return NotificationStateResolver.resolve(
            userEnabled = userEnabled,
            systemNotificationsEnabled = sysEnabled,
            requiresRuntimePermission = needsPerm,
            runtimePermissionGranted = permGranted
        )
    }

    fun biometricStatus(context: Context): BiometricHardwareStatus {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val bm = context.getSystemService(BiometricManager::class.java)
                    ?: return BiometricHardwareStatus.UNSUPPORTED
                val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                } else {
                    @Suppress("DEPRECATION")
                    bm.canAuthenticate()
                }
                when (code) {
                    BiometricManager.BIOMETRIC_SUCCESS -> BiometricHardwareStatus.READY
                    BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricHardwareStatus.NOT_ENROLLED
                    BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE,
                    BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE,
                    BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED -> BiometricHardwareStatus.UNSUPPORTED
                    else -> BiometricHardwareStatus.UNKNOWN
                }
            } catch (_: Exception) {
                BiometricHardwareStatus.UNSUPPORTED
            }
        } else {
            BiometricHardwareStatus.UNKNOWN
        }
    }

    fun readVersionInfo(context: Context): AppVersionInfo {
        return try {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, 0)
            }
            val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else {
                @Suppress("DEPRECATION")
                info.versionCode.toLong()
            }
            AppVersionInfo(info.versionName.orEmpty().ifBlank { "1.0.0" }, code)
        } catch (_: Exception) {
            AppVersionInfo("—", 0L)
        }
    }

    fun getVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
}

object AttendXFeedbackEngine {

    /** Plays a tactile pulse ONLY when triggered explicitly by user interaction. Returns false if unavailable. */
    fun triggerHaptic(context: Context, pattern: HapticPattern, intensity: Float): Boolean {
        val vibrator = DeviceCapabilities.getVibrator(context) ?: return false
        if (!vibrator.hasVibrator()) return false
        return try {
            val amp = (intensity.coerceIn(0.1f, 1f) * 255f).toInt().coerceIn(1, 255)
            val effect = when (pattern) {
                HapticPattern.SINGLE -> VibrationEffect.createOneShot(18L, amp)
                HapticPattern.DOUBLE -> VibrationEffect.createWaveform(longArrayOf(0, 25, 65, 25), intArrayOf(0, amp, 0, amp), -1)
                HapticPattern.ALERT -> VibrationEffect.createOneShot(120L, amp)
            }
            vibrator.vibrate(effect)
            true
        } catch (_: Exception) {
            false
        }
    }

    /** Plays a soft confirmation tone ONLY on explicit trigger. Never call automatically on screen open. */
    fun playChime(volume: Float): Boolean {
        return try {
            val vol = (volume.coerceIn(0f, 1f) * 100f).toInt().coerceIn(0, 100)
            if (vol <= 0) return true
            val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, vol)
            tone.startTone(ToneGenerator.TONE_PROP_BEEP, 90)
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                runCatching { tone.release() }
            }, 220L)
            true
        } catch (_: Exception) {
            false
        }
    }
}

/** Manual-only Text-to-Speech wrapper. Never speaks automatically when created or when a screen opens. */
class SafeTtsPreviewHelper(context: Context) {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var ready = false

    fun speak(text: String, speed: Float, volume: Float, onResult: (Boolean, String) -> Unit) {
        if (tts == null) {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val langResult = tts?.setLanguage(Locale.getDefault())
                    ready = langResult != TextToSpeech.LANG_MISSING_DATA && langResult != TextToSpeech.LANG_NOT_SUPPORTED
                    if (ready) {
                        doSpeak(text, speed, volume, onResult)
                    } else {
                        onResult(false, "Text-to-Speech language pack is unavailable on this device.")
                    }
                } else {
                    ready = false
                    onResult(false, "Android Text-to-Speech engine is unavailable on this device.")
                }
            }
        } else if (ready) {
            doSpeak(text, speed, volume, onResult)
        } else {
            onResult(false, "Text-to-Speech engine is still initializing or unavailable.")
        }
    }

    private fun doSpeak(text: String, speed: Float, volume: Float, onResult: (Boolean, String) -> Unit) {
        try {
            tts?.setSpeechRate(speed.coerceIn(0.5f, 2f))
            val params = android.os.Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0f, 1f))
            }
            val code = tts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, "attendx_tts_preview")
            if (code == TextToSpeech.SUCCESS) {
                onResult(true, "Playing voice preview.")
            } else {
                onResult(false, "Could not start voice preview.")
            }
        } catch (_: Exception) {
            onResult(false, "Voice preview failed.")
        }
    }

    fun release() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        ready = false
    }
}

/**
 * Lifecycle-aware opt-in shake gesture listener.
 * Automatically unregisters in ON_PAUSE and on dispose; ignores events when disabled or action == NONE.
 */
@Composable
fun LifecycleShakeEffect(
    enabled: Boolean,
    sensitivity: Float,
    baselineOffsetG: Float,
    onShakeTriggered: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentSensitivity by rememberUpdatedState(sensitivity)
    val currentBaseline by rememberUpdatedState(baselineOffsetG)
    val currentCallback by rememberUpdatedState(onShakeTriggered)
    var lastTriggerMs by remember { mutableLongStateOf(0L) }

    DisposableEffect(enabled, lifecycleOwner, context) {
        if (!enabled) return@DisposableEffect onDispose { }
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            ?: return@DisposableEffect onDispose { }
        val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            ?: return@DisposableEffect onDispose { }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val e = event ?: return
                val deltaG = ShakeDetectorMath.magnitudeDeltaG(
                    ax = e.values.getOrElse(0) { 0f },
                    ay = e.values.getOrElse(1) { 0f },
                    az = e.values.getOrElse(2) { 0f },
                    baselineOffsetG = currentBaseline
                )
                val now = System.currentTimeMillis()
                if (ShakeDetectorMath.shouldTrigger(deltaG, currentSensitivity, lastTriggerMs, now)) {
                    lastTriggerMs = now
                    currentCallback()
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
                Lifecycle.Event.ON_PAUSE -> sm.unregisterListener(listener)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            sm.unregisterListener(listener)
        }
    }
}
