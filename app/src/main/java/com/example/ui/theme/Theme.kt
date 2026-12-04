package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = StarlightGold,
    onPrimary = StarlightGoldInk,
    primaryContainer = StarlightGoldContainer,
    onPrimaryContainer = Color(0xFFFDE68A),
    secondary = SoftCelestialLavender,
    onSecondary = DeepNightInk,
    secondaryContainer = LavenderContainer,
    onSecondaryContainer = LavenderOnContainer,
    tertiary = BrightTeal,
    onTertiary = PeacockInk,
    tertiaryContainer = DarkTealContainer,
    onTertiaryContainer = PeacockAqua,
    background = MidnightBg,
    onBackground = StarlightWhite,
    surface = TwilightSurface,
    onSurface = StarlightWhite,
    surfaceVariant = ElevatedTwilight,
    onSurfaceVariant = StarlightMuted,
    outline = TwilightOutline,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = ErrorCrimsonContainer
)

private val LightColorScheme = lightColorScheme(
    primary = CelestialIndigo,
    onPrimary = Color.White,
    primaryContainer = CelestialIndigoLight,
    onPrimaryContainer = DeepNightInk,
    secondary = MarigoldSaffron,
    onSecondary = Color.White,
    secondaryContainer = MarigoldSoft,
    onSecondaryContainer = MarigoldInk,
    tertiary = PeacockTeal,
    onTertiary = Color.White,
    tertiaryContainer = PeacockAqua,
    onTertiaryContainer = PeacockInk,
    background = WarmIvory,
    onBackground = WarmCharcoal,
    surface = AlabasterWhite,
    onSurface = WarmCharcoal,
    surfaceVariant = SoftSand,
    onSurfaceVariant = MutedSlate,
    outline = WarmSandBorder,
    error = ErrorCrimson,
    onError = Color.White,
    errorContainer = ErrorCrimsonContainer,
    onErrorContainer = Color(0xFF410002)
)

@Composable
fun NakshatraTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NakshatraTypography,
        content = content
    )
}
