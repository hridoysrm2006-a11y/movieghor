package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MgDarkColorScheme = darkColorScheme(
    primary = MgNeonRed,
    onPrimary = MgTextPrimary,
    primaryContainer = MgCrimsonGlow,
    onPrimaryContainer = MgTextPrimary,
    secondary = MgNeonPurple,
    onSecondary = MgTextPrimary,
    secondaryContainer = MgRoyalVoid,
    onSecondaryContainer = MgElectricViolet,
    tertiary = MgElectricViolet,
    onTertiary = MgBlack,
    background = MgBlack,
    onBackground = MgTextPrimary,
    surface = MgDeepPurple,
    onSurface = MgTextPrimary,
    surfaceVariant = MgSurfaceElevated,
    onSurfaceVariant = MgTextSecondary,
    surfaceContainer = MgSurfaceCard,
    surfaceContainerHigh = MgSurfaceElevated,
    outline = MgGlassBorder,
    outlineVariant = MgRedBorder,
    error = MgNeonRed,
    onError = MgTextPrimary
)

val MgShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MgStreamingTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MgDarkColorScheme,
        typography = MgTypography,
        shapes = MgShapes,
        content = content
    )
}
