package com.geist.commandcenter.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Eagle Patrol / Wood Badge palette
val Forest950 = Color(0xFF0D1F17)
val Forest900 = Color(0xFF142D21)
val Forest800 = Color(0xFF1B3B2B)
val Forest700 = Color(0xFF244F39)
val Forest500 = Color(0xFF3E7D5E)
val Forest100 = Color(0xFFE4EFE9)

val Gold700 = Color(0xFF8F6419)
val Gold600 = Color(0xFFB07D24)
val Gold500 = Color(0xFFC89432)
val Gold400 = Color(0xFFDDB053)
val Gold100 = Color(0xFFFBF3DE)

val ParchmentBg = Color(0xFFF6F5F0)
val ParchmentMuted = Color(0xFFECEAE1)
val InkLight = Color(0xFF182320)
val InkMutedLight = Color(0xFF4F5E59)
val OutlineLight = Color(0xFFD9D5C9)

val SlateCanvasDark = Color(0xFF0E1619)
val SlateCardDark = Color(0xFF152125)
val SlateMutedDark = Color(0xFF1C2B30)
val InkDark = Color(0xFFEBF0EE)
val InkMutedDark = Color(0xFF98ACA6)
val OutlineDark = Color(0xFF293D44)

private val LightColors = lightColorScheme(
    primary = Forest800,
    onPrimary = Color.White,
    primaryContainer = Forest100,
    onPrimaryContainer = Forest900,
    secondary = Gold600,
    onSecondary = Color.White,
    secondaryContainer = Gold100,
    onSecondaryContainer = Forest950,
    tertiary = Color(0xFF0F766E),
    onTertiary = Color.White,
    background = ParchmentBg,
    onBackground = InkLight,
    surface = Color.White,
    onSurface = InkLight,
    surfaceVariant = ParchmentMuted,
    onSurfaceVariant = InkMutedLight,
    outline = OutlineLight,
    error = Color(0xFFB91C1C),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
)

private val DarkColors = darkColorScheme(
    primary = Gold400,
    onPrimary = Forest950,
    primaryContainer = Forest800,
    onPrimaryContainer = Forest100,
    secondary = Gold500,
    onSecondary = Forest950,
    secondaryContainer = Color(0xFF3E3016),
    onSecondaryContainer = Gold100,
    tertiary = Color(0xFF5EEAD4),
    onTertiary = Color(0xFF073B37),
    background = SlateCanvasDark,
    onBackground = InkDark,
    surface = SlateCardDark,
    onSurface = InkDark,
    surfaceVariant = SlateMutedDark,
    onSurfaceVariant = InkMutedDark,
    outline = OutlineDark,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF451616),
    onErrorContainer = Color(0xFFFECACA),
)

private val GeistTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
)

@Composable
fun GeistCommandCenterTheme(
    themeMode: String = "system",
    content: @Composable () -> Unit,
) {
    val useDark = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (useDark) DarkColors else LightColors,
        typography = GeistTypography,
        content = content,
    )
}
