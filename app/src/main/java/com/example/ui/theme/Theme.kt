package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkRoyaleColors = darkColorScheme(
    primary = NeonCyan,
    onPrimary = Color(0xFF001C22),
    primaryContainer = Color(0xFF003B47),
    onPrimaryContainer = Color(0xFFB5F7FF),
    secondary = RoyalGold,
    onSecondary = Color(0xFF281A00),
    secondaryContainer = Color(0xFF423000),
    onSecondaryContainer = Color(0xFFFFE5A6),
    tertiary = ElectricViolet,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF331452),
    onTertiaryContainer = Color(0xFFE9D2FF),
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = ObsidianSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    outline = BorderDark,
    outlineVariant = Color(0xFF1F243D),
    error = CrimsonError,
    onError = Color(0xFF2B000A)
)

private val LightRoyaleColors = lightColorScheme(
    primary = DeepRoyalBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E6FA),
    onPrimaryContainer = Color(0xFF062542),
    secondary = WarmGold,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFECC2),
    onSecondaryContainer = Color(0xFF382400),
    tertiary = DeepIndigo,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE2E0FF),
    onTertiaryContainer = Color(0xFF140D54),
    background = PorcelainBg,
    onBackground = TextPrimaryLight,
    surface = PorcelainSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = PorcelainSurfaceHigh,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF9FAFE),
    surfaceContainer = PorcelainSurfaceHigh,
    surfaceContainerHigh = PorcelainSurfaceHighest,
    outline = BorderLight,
    outlineVariant = Color(0xFFE3E8F6),
    error = Color(0xFFC62845),
    onError = Color.White
)

private val RoyaleShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DGRoyaleTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkRoyaleColors else LightRoyaleColors,
        typography = RoyaleTypography,
        shapes = RoyaleShapes,
        content = content
    )
}
