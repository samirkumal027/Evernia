package com.example.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

val EverniaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

data class EverniaThemeExtras(
    val isRgbTheme: Boolean = false,
    val rgbPhase: Float = 0f,
    val rgbPrimary: Color = Color(0xFF00E5FF),
    val rgbSecondary: Color = Color(0xFFA855F7),
    val reducedMotion: Boolean = false,
)

val LocalEverniaThemeExtras = staticCompositionLocalOf { EverniaThemeExtras() }

@Composable
fun rememberRgbGradientBrush(widthPx: Float = 800f): Brush {
    val extras = LocalEverniaThemeExtras.current
    val shift = extras.rgbPhase * widthPx
    val colors = listOf(
        Color(0xFF06B6D4), // Cyan
        Color(0xFF3B82F6), // Blue
        Color(0xFFA855F7), // Purple
        Color(0xFFEC4899), // Pink
        Color(0xFFEF4444), // Red
        Color(0xFF06B6D4), // Loop
    )
    return Brush.linearGradient(
        colors = colors,
        start = Offset(shift - widthPx, 0f),
        end = Offset(shift + widthPx, widthPx * 0.4f),
    )
}

@Composable
fun everniaCardBorder(width: Dp = 1.dp): BorderStroke {
    val extras = LocalEverniaThemeExtras.current
    return if (extras.isRgbTheme) {
        BorderStroke(width.coerceAtLeast(1.25.dp), rememberRgbGradientBrush())
    } else {
        BorderStroke(width, MaterialTheme.colorScheme.outlineVariant)
    }
}

private fun lerpRgbColor(phase: Float): Color {
    val stops = listOf(
        Color(0xFF06B6D4),
        Color(0xFF3B82F6),
        Color(0xFFA855F7),
        Color(0xFFEC4899),
        Color(0xFFEF4444),
        Color(0xFF06B6D4),
    )
    val scaled = (phase.coerceIn(0f, 1f)) * (stops.size - 1)
    val idx = scaled.toInt().coerceIn(0, stops.size - 2)
    val t = scaled - idx
    val a = stops[idx]
    val b = stops[idx + 1]
    return Color(
        red = a.red + (b.red - a.red) * t,
        green = a.green + (b.green - a.green) * t,
        blue = a.blue + (b.blue - a.blue) * t,
        alpha = 1f,
    )
}

@Composable
fun EverniaWorldTheme(
    themeMode: String = "dark",
    accentKey: String = "aurora",
    fontKey: String = "plus_jakarta_sans",
    fontScaleKey: String = "normal",
    languageCode: String = "en",
    isRtl: Boolean = false,
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit,
) {
    val isRgb = themeMode == "rgb"
    val darkTheme = when (themeMode) {
        "light" -> false
        "dark", "rgb" -> true
        else -> isSystemInDarkTheme()
    }

    val rgbPhase = if (isRgb && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "evernia_rgb_theme")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 6500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "rgb_phase",
        ).value
    } else if (isRgb) 0.25f else 0f

    val rgbPrimary = lerpRgbColor(rgbPhase)
    val rgbSecondary = lerpRgbColor((rgbPhase + 0.38f) % 1f)
    val accent = EverniaAccent.fromKey(accentKey)

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = if (isRgb) rgbPrimary else accent.primaryDark,
            onPrimary = Color(0xFF04070F),
            primaryContainer = if (isRgb) Color(0xFF151933) else accent.containerDark,
            onPrimaryContainer = EverniaIce,
            secondary = if (isRgb) rgbSecondary else accent.secondaryDark,
            onSecondary = Color(0xFF04070F),
            secondaryContainer = if (isRgb) Color(0xFF1C1634) else EverniaSlateHigh,
            onSecondaryContainer = EverniaIce,
            tertiary = EverniaSuccess,
            onTertiary = EverniaObsidian,
            background = if (isRgb) Color(0xFF05060D) else EverniaObsidian,
            onBackground = EverniaIce,
            surface = if (isRgb) Color(0xFF0A0C18) else EverniaMidnight,
            onSurface = EverniaIce,
            surfaceVariant = if (isRgb) Color(0xFF111427) else EverniaSlateSurface,
            onSurfaceVariant = EverniaIceMuted,
            surfaceContainerLowest = if (isRgb) Color(0xFF03040A) else EverniaObsidian,
            surfaceContainerLow = if (isRgb) Color(0xFF0A0C18) else EverniaMidnight,
            surfaceContainer = if (isRgb) Color(0xFF111427) else EverniaSlateSurface,
            surfaceContainerHigh = if (isRgb) Color(0xFF181C36) else EverniaSlateHigh,
            surfaceContainerHighest = Color(0xFF233252),
            outline = if (isRgb) rgbPrimary.copy(alpha = 0.65f) else EverniaSlateBorder,
            outlineVariant = if (isRgb) rgbSecondary.copy(alpha = 0.28f) else Color(0xFF1A2742),
            error = EverniaDanger,
            onError = EverniaPureWhite,
        )
    } else {
        lightColorScheme(
            primary = accent.primaryLight,
            onPrimary = EverniaPureWhite,
            primaryContainer = accent.containerLight,
            onPrimaryContainer = EverniaInk,
            secondary = accent.secondaryLight,
            onSecondary = EverniaPureWhite,
            secondaryContainer = EverniaMistHigh,
            onSecondaryContainer = EverniaInk,
            tertiary = EverniaSuccess,
            onTertiary = EverniaPureWhite,
            background = EverniaSnow,
            onBackground = EverniaInk,
            surface = EverniaPureWhite,
            onSurface = EverniaInk,
            surfaceVariant = EverniaMistSurface,
            onSurfaceVariant = EverniaInkMuted,
            surfaceContainerLowest = EverniaPureWhite,
            surfaceContainerLow = Color(0xFFF3F6FB),
            surfaceContainer = EverniaMistSurface,
            surfaceContainerHigh = EverniaMistHigh,
            surfaceContainerHighest = Color(0xFFD6E0EF),
            outline = EverniaMistBorder,
            outlineVariant = Color(0xFFDCE5F2),
            error = EverniaDanger,
            onError = EverniaPureWhite,
        )
    }

    val typography = buildEverniaTypography(fontKey = fontKey, fontScaleKey = fontScaleKey, languageCode = languageCode)
    val extras = EverniaThemeExtras(
        isRgbTheme = isRgb,
        rgbPhase = rgbPhase,
        rgbPrimary = rgbPrimary,
        rgbSecondary = rgbSecondary,
        reducedMotion = reducedMotion,
    )
    val direction = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalEverniaThemeExtras provides extras,
        LocalLayoutDirection provides direction,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = EverniaShapes,
            content = content,
        )
    }
}
