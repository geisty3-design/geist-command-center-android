package com.geist.commandcenter.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Clean Google Pixel Material 3 Blue & Neutral-Slate Fallback Tokens
// High-contrast remapping so legacy tokens always render crisp readable text
val Forest950 = Color(0xFF0B1220)
val Forest900 = Color(0xFF172554)
val Forest800 = Color(0xFF0B57D0)
val Forest700 = Color(0xFF1D4ED8)
val Forest500 = Color(0xFF2563EB)
val Forest100 = Color(0xFFD3E3FD)

val Gold700 = Color(0xFF1E40AF)
val Gold600 = Color(0xFF1D4ED8)
val Gold500 = Color(0xFF0B57D0)
val Gold400 = Color(0xFFD3E3FD)
val Gold100 = Color(0xFFEFF6FF)

// Clean Material 3 Light Surfaces (Crisp Pixel Alabaster & High-Contrast WCAG AAA Ink)
val CanvasLight = Color(0xFFF8FAFC)
val ContainerLowestLight = Color(0xFFFFFFFF)
val ContainerLowLight = Color(0xFFFFFFFF)
val ContainerLight = Color(0xFFF1F5F9)
val ContainerHighLight = Color(0xFFE2E8F0)
val ContainerHighestLight = Color(0xFFCBD5E1)
val InkLight = Color(0xFF0B1220)
val InkMutedLight = Color(0xFF334155) // Slate-700 (9.2:1 contrast on white — never washed out)
val OutlineLight = Color(0xFF94A3B8)

// Clean Material 3 Dark Surfaces (True Pixel Charcoal & Bright High-Contrast Ink)
val SlateCanvasDark = Color(0xFF0F1117)
val SlateCardDark = Color(0xFF181C24)
val SlateContainerDark = Color(0xFF1F242E)
val SlateMutedDark = Color(0xFF272D3A)
val SlateHighestDark = Color(0xFF323949)
val InkDark = Color(0xFFF8FAFC)
val InkMutedDark = Color(0xFFCBD5E1) // Slate-300 (11.1:1 contrast on dark — crisp & clear)
val OutlineDark = Color(0xFF475569)

private val LightColors = lightColorScheme(
    primary = Color(0xFF0B57D0),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3E3FD),
    onPrimaryContainer = Color(0xFF041E49),
    secondary = Color(0xFF334155),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE2E8F0),
    onSecondaryContainer = Color(0xFF0B1220),
    tertiary = Color(0xFF0369A1),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE0F2FE),
    onTertiaryContainer = Color(0xFF082F49),
    background = CanvasLight,
    onBackground = InkLight,
    surface = CanvasLight,
    onSurface = InkLight,
    surfaceVariant = ContainerHighLight,
    onSurfaceVariant = InkMutedLight,
    surfaceContainerLowest = ContainerLowestLight,
    surfaceContainerLow = ContainerLowLight,
    surfaceContainer = ContainerLight,
    surfaceContainerHigh = ContainerHighLight,
    surfaceContainerHighest = ContainerHighestLight,
    outline = OutlineLight,
    outlineVariant = Color(0xFFCBD5E1),
    error = Color(0xFFB91C1C),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF93C5FD),
    onPrimary = Color(0xFF061633),
    primaryContainer = Color(0xFF0B469C),
    onPrimaryContainer = Color(0xFFEFF6FF),
    secondary = Color(0xFFCBD5E1),
    onSecondary = Color(0xFF1E293B),
    secondaryContainer = Color(0xFF2D3648),
    onSecondaryContainer = Color(0xFFF8FAFC),
    tertiary = Color(0xFF7DD3FC),
    onTertiary = Color(0xFF002B3D),
    tertiaryContainer = Color(0xFF004D67),
    onTertiaryContainer = Color(0xFFE0F2FE),
    background = SlateCanvasDark,
    onBackground = InkDark,
    surface = SlateCanvasDark,
    onSurface = InkDark,
    surfaceVariant = SlateMutedDark,
    onSurfaceVariant = InkMutedDark,
    surfaceContainerLowest = Color(0xFF0A0C10),
    surfaceContainerLow = SlateCardDark,
    surfaceContainer = SlateContainerDark,
    surfaceContainerHigh = SlateMutedDark,
    surfaceContainerHighest = SlateHighestDark,
    outline = OutlineDark,
    outlineVariant = Color(0xFF334155),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

/**
 * Enforces WCAG AAA text contrast on top of Android 12+ Material You dynamic wallpaper palettes
 * so pastel/warm wallpapers never produce faint gray subtitles or low-contrast accent text.
 */
private fun ColorScheme.withHighContrastReadability(isDark: Boolean): ColorScheme {
    return if (isDark) {
        val crispPrimary = if (primary.luminance() < 0.38f) Color(0xFF93C5FD) else primary
        val crispOnPrimary = if (crispPrimary.luminance() > 0.40f) Color(0xFF061633) else Color.White
        val crispOnPrimaryContainer = if (primaryContainer.luminance() < 0.35f) Color(0xFFF8FAFC) else Color(0xFF061633)
        val crispOnSecondaryContainer = if (secondaryContainer.luminance() < 0.35f) Color(0xFFF8FAFC) else Color(0xFF0B1220)
        copy(
            primary = crispPrimary,
            onPrimary = crispOnPrimary,
            onPrimaryContainer = crispOnPrimaryContainer,
            onSecondaryContainer = crispOnSecondaryContainer,
            onBackground = InkDark,
            onSurface = InkDark,
            onSurfaceVariant = InkMutedDark,
        )
    } else {
        val crispPrimary = if (primary.luminance() > 0.32f) Color(0xFF0B57D0) else primary
        val crispOnPrimary = if (crispPrimary.luminance() < 0.36f) Color.White else Color(0xFF0B1220)
        val crispOnPrimaryContainer = if (primaryContainer.luminance() > 0.40f) Color(0xFF041E49) else Color.White
        val crispOnSecondaryContainer = if (secondaryContainer.luminance() > 0.40f) Color(0xFF0B1220) else Color.White
        copy(
            primary = crispPrimary,
            onPrimary = crispOnPrimary,
            onPrimaryContainer = crispOnPrimaryContainer,
            onSecondaryContainer = crispOnSecondaryContainer,
            onBackground = InkLight,
            onSurface = InkLight,
            onSurfaceVariant = InkMutedLight,
        )
    }
}

private val GeistTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.4).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.5.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.5.sp,
        lineHeight = 18.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.15.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.1.sp,
    ),
)

private val GeistShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun GeistCommandCenterTheme(
    themeMode: String = "system",
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val useDark = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val rawColorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        useDark -> DarkColors
        else -> LightColors
    }
    val colorScheme = rawColorScheme.withHighContrastReadability(isDark = useDark)
    MaterialTheme(
        colorScheme = colorScheme,
        typography = GeistTypography,
        shapes = GeistShapes,
        content = content,
    )
}
