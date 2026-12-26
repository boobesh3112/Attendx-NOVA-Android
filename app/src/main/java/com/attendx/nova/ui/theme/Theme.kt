package com.attendx.nova.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.attendx.nova.ui.components.LocalHapticsEnabled
import com.attendx.nova.ui.components.LocalSystemReducedMotion

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    AMOLED("AMOLED")
}

enum class AccentOption(val label: String, val primary: Color, val container: Color) {
    PURPLE("Nova Violet", AccentPurple, AccentPurpleDeep),
    BLUE("Electric Blue", AccentBlue, Color(0xFF2563EB)),
    GREEN("Emerald", AccentGreen, Color(0xFF16A34A)),
    ORANGE("Sunset", AccentOrange, Color(0xFFEA580C)),
    PINK("Orchid Pink", AccentPink, Color(0xFFDB2777)),
    TEAL("Cyan Teal", AccentTeal, Color(0xFF0D9488))
}

enum class AnimationMode(val label: String) {
    HIGH("High"),
    BALANCED("Balanced"),
    OFF("Off")
}

@Immutable
data class AttendXExtendedColors(
    val isDark: Boolean,
    val backgroundTop: Color,
    val backgroundBottom: Color,
    val backgroundGlow: Color,
    val glassSurface: Color,
    val glassSurfaceElevated: Color,
    val glassBorder: Color,
    val dockSurface: Color,
    val accent: Color,
    val accentContainer: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val subtleFill: Color
)

val LocalAttendXColors = staticCompositionLocalOf {
    AttendXExtendedColors(
        isDark = true,
        backgroundTop = DarkBackgroundGlow,
        backgroundBottom = DarkBackground,
        backgroundGlow = AccentPurpleDeep.copy(alpha = 0.25f),
        glassSurface = DarkSurfaceContainer.copy(alpha = 0.72f),
        glassSurfaceElevated = DarkSurfaceHigh.copy(alpha = 0.82f),
        glassBorder = DarkOutlineVariant.copy(alpha = 0.55f),
        dockSurface = DarkSurfaceHigh.copy(alpha = 0.92f),
        accent = AccentPurple,
        accentContainer = AccentPurpleDeep,
        textPrimary = DarkOnBackground,
        textSecondary = DarkOnSurfaceVariant,
        subtleFill = Color.White.copy(alpha = 0.06f)
    )
}

val LocalAnimationMode = staticCompositionLocalOf { AnimationMode.BALANCED }
val LocalAnimatedIconsEnabled = staticCompositionLocalOf { true }

private val AttendXShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun AttendXNovaTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    accentOption: AccentOption = AccentOption.PURPLE,
    animationMode: AnimationMode = AnimationMode.BALANCED,
    animatedIconsEnabled: Boolean = true,
    dynamicThemeEnabled: Boolean = false,
    hapticsEnabled: Boolean = true,
    systemReducedMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val useDynamicScheme = dynamicThemeEnabled && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S
    val effectiveAccentPrimary = if (useDynamicScheme) {
        if (themeMode == ThemeMode.LIGHT) {
            androidx.compose.material3.dynamicLightColorScheme(context).primary
        } else {
            androidx.compose.material3.dynamicDarkColorScheme(context).primary
        }
    } else accentOption.primary
    val effectiveAccentContainer = if (useDynamicScheme) {
        if (themeMode == ThemeMode.LIGHT) {
            androidx.compose.material3.dynamicLightColorScheme(context).primary
        } else {
            androidx.compose.material3.dynamicDarkColorScheme(context).primaryContainer
        }
    } else accentOption.container

    val colorScheme = when (themeMode) {
        ThemeMode.LIGHT -> lightColorScheme(
            primary = effectiveAccentContainer,
            onPrimary = Color.White,
            primaryContainer = effectiveAccentPrimary.copy(alpha = 0.16f),
            onPrimaryContainer = effectiveAccentContainer,
            secondary = Color(0xFF6A4FA0),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFEADDFF),
            onSecondaryContainer = Color(0xFF3B1E6F),
            tertiary = AccentTeal,
            background = LightBackground,
            onBackground = LightOnBackground,
            surface = LightSurface,
            onSurface = LightOnBackground,
            surfaceVariant = LightSurfaceHigh,
            onSurfaceVariant = LightOnSurfaceVariant,
            surfaceContainerLowest = LightSurfaceContainer,
            surfaceContainerLow = LightSurfaceLow,
            surfaceContainer = LightSurfaceContainer,
            surfaceContainerHigh = LightSurfaceHigh,
            surfaceContainerHighest = LightSurfaceHighest,
            outline = LightOutline,
            outlineVariant = LightOutlineVariant,
            error = Color(0xFFDC2626),
            onError = Color.White
        )

        ThemeMode.AMOLED -> darkColorScheme(
            primary = effectiveAccentPrimary,
            onPrimary = Color(0xFF14002E),
            primaryContainer = effectiveAccentContainer,
            onPrimaryContainer = Color.White,
            secondary = effectiveAccentPrimary,
            onSecondary = Color(0xFF1F0D3D),
            secondaryContainer = Color(0xFF281845),
            onSecondaryContainer = Color(0xFFEADDFF),
            tertiary = Color(0xFF2DD4BF),
            background = AmoledBackground,
            onBackground = DarkOnBackground,
            surface = AmoledSurface,
            onSurface = DarkOnBackground,
            surfaceVariant = AmoledSurfaceHigh,
            onSurfaceVariant = DarkOnSurfaceVariant,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = AmoledSurface,
            surfaceContainer = AmoledSurfaceContainer,
            surfaceContainerHigh = AmoledSurfaceHigh,
            surfaceContainerHighest = Color(0xFF27183D),
            outline = DarkOutline,
            outlineVariant = AmoledOutlineVariant,
            error = Color(0xFFF87171),
            onError = Color(0xFF450A0A)
        )

        ThemeMode.DARK -> darkColorScheme(
            primary = effectiveAccentPrimary,
            onPrimary = Color(0xFF1D0045),
            primaryContainer = effectiveAccentContainer,
            onPrimaryContainer = Color.White,
            secondary = Color(0xFFD2BBFF),
            onSecondary = Color(0xFF3B1E6F),
            secondaryContainer = Color(0xFF3B1E6F),
            onSecondaryContainer = Color(0xFFEADDFF),
            tertiary = Color(0xFF2DD4BF),
            background = DarkBackground,
            onBackground = DarkOnBackground,
            surface = DarkSurface,
            onSurface = DarkOnBackground,
            surfaceVariant = DarkSurfaceHigh,
            onSurfaceVariant = DarkOnSurfaceVariant,
            surfaceContainerLowest = DarkBackground,
            surfaceContainerLow = DarkSurfaceLow,
            surfaceContainer = DarkSurfaceContainer,
            surfaceContainerHigh = DarkSurfaceHigh,
            surfaceContainerHighest = DarkSurfaceHighest,
            outline = DarkOutline,
            outlineVariant = DarkOutlineVariant,
            error = Color(0xFFF87171),
            onError = Color(0xFF450A0A)
        )
    }

    val extendedColors = when (themeMode) {
        ThemeMode.LIGHT -> AttendXExtendedColors(
            isDark = false,
            backgroundTop = LightBackgroundGlow,
            backgroundBottom = LightBackground,
            backgroundGlow = effectiveAccentPrimary.copy(alpha = 0.14f),
            glassSurface = Color.White.copy(alpha = 0.84f),
            glassSurfaceElevated = Color.White.copy(alpha = 0.94f),
            glassBorder = LightOutlineVariant.copy(alpha = 0.72f),
            dockSurface = Color.White.copy(alpha = 0.94f),
            accent = effectiveAccentPrimary,
            accentContainer = effectiveAccentContainer,
            textPrimary = LightOnBackground,
            textSecondary = LightOnSurfaceVariant,
            subtleFill = effectiveAccentContainer.copy(alpha = 0.06f)
        )

        ThemeMode.AMOLED -> AttendXExtendedColors(
            isDark = true,
            backgroundTop = AmoledBackgroundGlow,
            backgroundBottom = Color.Black,
            backgroundGlow = effectiveAccentContainer.copy(alpha = 0.22f),
            glassSurface = AmoledSurfaceContainer.copy(alpha = 0.92f),
            glassSurfaceElevated = AmoledSurfaceHigh.copy(alpha = 0.96f),
            glassBorder = AmoledOutlineVariant.copy(alpha = 0.70f),
            dockSurface = Color(0xFF0E0916).copy(alpha = 0.96f),
            accent = effectiveAccentPrimary,
            accentContainer = effectiveAccentContainer,
            textPrimary = DarkOnBackground,
            textSecondary = DarkOnSurfaceVariant,
            subtleFill = Color.White.copy(alpha = 0.05f)
        )

        ThemeMode.DARK -> AttendXExtendedColors(
            isDark = true,
            backgroundTop = DarkBackgroundGlow,
            backgroundBottom = DarkBackground,
            backgroundGlow = effectiveAccentContainer.copy(alpha = 0.26f),
            glassSurface = DarkSurfaceContainer.copy(alpha = 0.76f),
            glassSurfaceElevated = DarkSurfaceHigh.copy(alpha = 0.86f),
            glassBorder = DarkOutlineVariant.copy(alpha = 0.56f),
            dockSurface = DarkSurfaceHigh.copy(alpha = 0.94f),
            accent = effectiveAccentPrimary,
            accentContainer = effectiveAccentContainer,
            textPrimary = DarkOnBackground,
            textSecondary = DarkOnSurfaceVariant,
            subtleFill = Color.White.copy(alpha = 0.06f)
        )
    }

    CompositionLocalProvider(
        LocalAttendXColors provides extendedColors,
        LocalAnimationMode provides animationMode,
        LocalAnimatedIconsEnabled provides animatedIconsEnabled,
        LocalHapticsEnabled provides hapticsEnabled,
        LocalSystemReducedMotion provides systemReducedMotion
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AttendXTypography,
            shapes = AttendXShapes,
            content = content
        )
    }
}
