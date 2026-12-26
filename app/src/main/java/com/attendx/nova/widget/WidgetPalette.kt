package com.attendx.nova.widget

import androidx.compose.ui.graphics.Color
import com.attendx.nova.ui.theme.AccentPink
import com.attendx.nova.ui.theme.AccentPurple
import com.attendx.nova.ui.theme.AccentPurpleDeep
import com.attendx.nova.ui.theme.StatusAbsent
import com.attendx.nova.ui.theme.StatusHoliday
import com.attendx.nova.ui.theme.StatusInfo
import com.attendx.nova.ui.theme.StatusLeave
import com.attendx.nova.ui.theme.StatusPresent
import com.attendx.nova.ui.theme.ThemeMode

/**
 * Resolved launcher-compatible color palette matching AttendX Nova's
 * Dark Violet, Light Lavender, and AMOLED Black themes.
 */
data class WidgetPalette(
    val themeMode: ThemeMode,
    val backgroundArgb: Int,
    val backgroundEndArgb: Int,
    val surfaceArgb: Int,
    val surfaceElevatedArgb: Int,
    val borderArgb: Int,
    val accent: Color,
    val accentDeep: Color,
    val pink: Color,
    val cyan: Color,
    val green: Color,
    val amber: Color,
    val red: Color,
    val holiday: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val trackArgb: Int,
    val bgDrawableRes: Int,
    val surfaceDrawableRes: Int
) {
    val background: Color get() = Color(backgroundArgb)
    val surface: Color get() = Color(surfaceArgb)
    val surfaceElevated: Color get() = Color(surfaceElevatedArgb)
    val border: Color get() = Color(borderArgb)

    fun statusColor(percentage: Float?, threshold: Int): Color = when {
        percentage == null -> textSecondary
        percentage >= threshold -> green
        percentage >= (threshold - 15).coerceAtLeast(40) -> amber
        else -> red
    }

    companion object {
        fun forTheme(themeMode: ThemeMode): WidgetPalette = when (themeMode) {
            ThemeMode.LIGHT -> WidgetPalette(
                themeMode = ThemeMode.LIGHT,
                backgroundArgb = 0xFFF7F2FC.toInt(),
                backgroundEndArgb = 0xFFE8DDFB.toInt(),
                surfaceArgb = 0xFFFFFFFF.toInt(),
                surfaceElevatedArgb = 0xFFEDE5F4.toInt(),
                borderArgb = 0xFFD0C4E0.toInt(),
                accent = AccentPurpleDeep,
                accentDeep = AccentPurpleDeep,
                pink = Color(0xFFDB2777),
                cyan = Color(0xFF0284C7),
                green = Color(0xFF16A34A),
                amber = Color(0xFFD97706),
                red = Color(0xFFDC2626),
                holiday = Color(0xFFE11D48),
                textPrimary = Color(0xFF1D1A24),
                textSecondary = Color(0xFF564F64),
                trackArgb = 0xFFE2D8F0.toInt(),
                bgDrawableRes = com.attendx.nova.R.drawable.widget_bg_light,
                surfaceDrawableRes = com.attendx.nova.R.drawable.widget_surface_light
            )

            ThemeMode.AMOLED -> WidgetPalette(
                themeMode = ThemeMode.AMOLED,
                backgroundArgb = 0xFF000000.toInt(),
                backgroundEndArgb = 0xFF0D0619.toInt(),
                surfaceArgb = 0xFF120B1C.toInt(),
                surfaceElevatedArgb = 0xFF1D122E.toInt(),
                borderArgb = 0xFF3E295E.toInt(),
                accent = AccentPurple,
                accentDeep = AccentPurpleDeep,
                pink = AccentPink,
                cyan = StatusInfo,
                green = StatusPresent,
                amber = StatusLeave,
                red = StatusAbsent,
                holiday = StatusHoliday,
                textPrimary = Color(0xFFF7F2FF),
                textSecondary = Color(0xFFBBAFD1),
                trackArgb = 0xFF281A3D.toInt(),
                bgDrawableRes = com.attendx.nova.R.drawable.widget_bg_amoled,
                surfaceDrawableRes = com.attendx.nova.R.drawable.widget_surface_amoled
            )

            ThemeMode.DARK -> WidgetPalette(
                themeMode = ThemeMode.DARK,
                backgroundArgb = 0xFF190C30.toInt(),
                backgroundEndArgb = 0xFF0B0612.toInt(),
                surfaceArgb = 0xFF24133D.toInt(),
                surfaceElevatedArgb = 0xFF311B52.toInt(),
                borderArgb = 0xFF4F3772.toInt(),
                accent = AccentPurple,
                accentDeep = AccentPurpleDeep,
                pink = AccentPink,
                cyan = StatusInfo,
                green = StatusPresent,
                amber = StatusLeave,
                red = StatusAbsent,
                holiday = StatusHoliday,
                textPrimary = Color(0xFFF5F0FF),
                textSecondary = Color(0xFFCBC0DE),
                trackArgb = 0xFF372257.toInt(),
                bgDrawableRes = com.attendx.nova.R.drawable.widget_bg_dark,
                surfaceDrawableRes = com.attendx.nova.R.drawable.widget_surface_dark
            )
        }
    }
}
