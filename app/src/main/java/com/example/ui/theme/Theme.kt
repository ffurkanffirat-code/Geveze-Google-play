package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val CockpitDarkColorScheme = darkColorScheme(
    primary = AmberGlow,
    onPrimary = Color(0xFF241100),
    primaryContainer = Color(0xFF3D220D),
    onPrimaryContainer = Color(0xFFFFDFB8),
    secondary = NavBlue,
    onSecondary = Color(0xFF021622),
    secondaryContainer = Color(0xFF0C2A3B),
    onSecondaryContainer = Color(0xFFC2EBFF),
    tertiary = LiveCrimson,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF47131B),
    onTertiaryContainer = Color(0xFFFFD6DA),
    background = CockpitBgDark,
    onBackground = CockpitOnBgDark,
    surface = CockpitSurfaceDark,
    onSurface = CockpitOnBgDark,
    surfaceVariant = CockpitSurfaceElevatedDark,
    onSurfaceVariant = CockpitOnSurfaceMutedDark,
    surfaceContainerLowest = CockpitBgDark,
    surfaceContainerLow = CockpitSurfaceDark,
    surfaceContainer = CockpitSurfaceElevatedDark,
    surfaceContainerHigh = CockpitSurfaceHighDark,
    surfaceContainerHighest = Color(0xFF242F40),
    outline = CockpitBorderDark,
    outlineVariant = Color(0xFF1A222E),
    error = LiveCrimson,
    onError = Color.White,
)

private val CockpitLightColorScheme = lightColorScheme(
    primary = Color(0xFFC4640E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE5CC),
    onPrimaryContainer = Color(0xFF331800),
    secondary = TelemetryCyanDark,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCDEEF8),
    onSecondaryContainer = Color(0xFF042D38),
    tertiary = LiveCrimsonDark,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDADE),
    onTertiaryContainer = Color(0xFF41000B),
    background = CockpitBgLight,
    onBackground = CockpitOnBgLight,
    surface = CockpitSurfaceLight,
    onSurface = CockpitOnBgLight,
    surfaceVariant = CockpitSurfaceElevatedLight,
    onSurfaceVariant = CockpitOnSurfaceMutedLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = CockpitBgLight,
    surfaceContainer = CockpitSurfaceElevatedLight,
    surfaceContainerHigh = CockpitSurfaceHighLight,
    surfaceContainerHighest = Color(0xFFC4D3E3),
    outline = CockpitBorderLight,
    outlineVariant = Color(0xFFD5DFEB),
    error = LiveCrimsonDark,
    onError = Color.White,
)

val CockpitShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun YolMedyaTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) CockpitDarkColorScheme else CockpitLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = YolMedyaTypography,
        shapes = CockpitShapes,
        content = content,
    )
}
