package com.geist.commandcenter.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Eagle Patrol / Wood Badge Expressive Tonal Palette
val Forest950 = Color(0xFF0A1A13)
val Forest900 = Color(0xFF10261C)
val Forest800 = Color(0xFF183829)
val Forest700 = Color(0xFF214D38)
val Forest500 = Color(0xFF397A5B)
val Forest100 = Color(0xFFDCEEE4)

val Gold700 = Color(0xFF8A6014)
val Gold600 = Color(0xFFAC7A1E)
val Gold500 = Color(0xFFC89432)
val Gold400 = Color(0xFFE3B65B)
val Gold100 = Color(0xFFFCF2DA)

// Modern Android 18 Tonal Surface Hierarchy (Light — Crisp Sage-Alabaster Tones)
val CanvasLight = Color(0xFFF3F6F4)
val ContainerLowestLight = Color(0xFFFFFFFF)
val ContainerLowLight = Color(0xFFFFFFFF)
val ContainerLight = Color(0xFFEBF0ED)
val ContainerHighLight = Color(0xFFE2E9E5)
val ContainerHighestLight = Color(0xFFD8E2DC)
val InkLight = Color(0xFF111C18)
val InkMutedLight = Color(0xFF495B53)
val OutlineLight = Color(0xFFC6D3CC)

// Modern Android 18 Tonal Surface Hierarchy (Dark — Deep OLED Pine-Obsidian Tones)
val SlateCanvasDark = Color(0xFF0B1110)
val SlateCardDark = Color(0xFF131C1A)
val SlateContainerDark = Color(0xFF182421)
val SlateMutedDark = Color(0xFF1E2D29)
val SlateHighestDark = Color(0xFF263833)
val InkDark = Color(0xFFECF3F0)
val InkMutedDark = Color(0xFF9AB0A7)
val OutlineDark = Color(0xFF2C3F39)

private val LightColors = lightColorScheme(
    primary = Forest800,
    onPrimary = Color.White,
    primaryContainer = Forest100,
    onPrimaryContainer = Forest950,
    secondary = Gold600,
    onSecondary = Color.White,
    secondaryContainer = Gold100,
    onSecondaryContainer = Forest950,
    tertiary = Color(0xFF0D746D),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCCFBF1),
    onTertiaryContainer = Color(0xFF042F2E),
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
    outlineVariant = OutlineLight.copy(alpha = 0.55f),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

private val DarkColors = darkColorScheme(
    primary = Gold400,
    onPrimary = Forest950,
    primaryContainer = Forest700,
    onPrimaryContainer = Forest100,
    secondary = Color(0xFF7AD3A8),
    onSecondary = Forest950,
    secondaryContainer = Color(0xFF23382E),
    onSecondaryContainer = Color(0xFFD5F5E4),
    tertiary = Color(0xFF5EEAD4),
    onTertiary = Color(0xFF063733),
    tertiaryContainer = Color(0xFF114E48),
    onTertiaryContainer = Color(0xFFCCFBF1),
    background = SlateCanvasDark,
    onBackground = InkDark,
    surface = SlateCanvasDark,
    onSurface = InkDark,
    surfaceVariant = SlateMutedDark,
    onSurfaceVariant = InkMutedDark,
    surfaceContainerLowest = Color(0xFF070C0B),
    surfaceContainerLow = SlateCardDark,
    surfaceContainer = SlateContainerDark,
    surfaceContainerHigh = SlateMutedDark,
    surfaceContainerHighest = SlateHighestDark,
    outline = OutlineDark,
    outlineVariant = OutlineDark.copy(alpha = 0.6f),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

// Android 18 / Material 3 Expressive Geometric Sans Typography (No legacy Serif!)
private val GeistTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.8).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.6).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.5).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.15).sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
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
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.4.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.2.sp,
    ),
)

// Android 18 Squircle & Capsule Shape Tokens
private val GeistShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp),
)

@Composable
fun GeistCommandCenterTheme(
    themeMode: String = "system",
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val useDark = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        useDark -> DarkColors
        else -> LightColors
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = GeistTypography,
        shapes = GeistShapes,
        content = content,
    )
}
