package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

enum class AppThemeMode(val displayName: String) {
    DARK_GREEN("Dark Green (Default)"),
    EMERALD_GREEN("Emerald Green"),
    BLUE("Ocean Blue"),
    PURPLE("Royal Purple"),
    NEUTRAL_DARK("Neutral Dark"),
    LIGHT("Clean Light")
}

private fun getDarkColorScheme(accentPrimary: Color, accentContainer: Color, accentLight: Color): ColorScheme {
    return darkColorScheme(
        primary = accentPrimary,
        onPrimary = Color.White,
        primaryContainer = accentContainer,
        onPrimaryContainer = accentLight,
        secondary = accentLight,
        onSecondary = Color.Black,
        background = BackgroundCharcoal,
        onBackground = TextPrimaryDark,
        surface = SurfaceDark,
        onSurface = TextPrimaryDark,
        surfaceVariant = SurfaceVariantDark,
        onSurfaceVariant = TextSecondaryDark,
        outline = BorderDark,
        error = ExpenseRed,
        onError = Color.White
    )
}

private val LightScheme = lightColorScheme(
    primary = AccentGreen,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1FAE5),
    onPrimaryContainer = Color(0xFF065F46),
    secondary = AccentBlue,
    onSecondary = Color.White,
    background = BackgroundLight,
    onBackground = TextPrimaryLight,
    surface = SurfaceLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = TextSecondaryLight,
    outline = BorderLight,
    error = ExpenseRed,
    onError = Color.White
)

@Composable
fun KhorchaTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK_GREEN,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        AppThemeMode.DARK_GREEN -> getDarkColorScheme(AccentGreen, AccentGreenContainer, AccentGreenLight)
        AppThemeMode.EMERALD_GREEN -> getDarkColorScheme(AccentEmerald, AccentEmeraldContainer, AccentEmeraldLight)
        AppThemeMode.BLUE -> getDarkColorScheme(AccentBlue, AccentBlueContainer, AccentBlueLight)
        AppThemeMode.PURPLE -> getDarkColorScheme(AccentPurple, AccentPurpleContainer, AccentPurpleLight)
        AppThemeMode.NEUTRAL_DARK -> getDarkColorScheme(AccentNeutral, AccentNeutralContainer, AccentNeutralLight)
        AppThemeMode.LIGHT -> LightScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
