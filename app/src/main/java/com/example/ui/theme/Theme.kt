package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val RielzDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = ObsidianAbyss,
    primaryContainer = OceanElevated,
    onPrimaryContainer = IceCyan,
    secondary = GlacialMint,
    onSecondary = ObsidianAbyss,
    secondaryContainer = MintContainer,
    onSecondaryContainer = GlacialMint,
    tertiary = NeonMagenta,
    onTertiary = ObsidianAbyss,
    tertiaryContainer = OceanSurface,
    onTertiaryContainer = TextPrimary,
    background = ObsidianAbyss,
    onBackground = TextPrimary,
    surface = OceanMidnight,
    onSurface = TextPrimary,
    surfaceVariant = OceanSurface,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianAbyss,
    surfaceContainerLow = ObsidianDeep,
    surfaceContainer = OceanMidnight,
    surfaceContainerHigh = OceanSurface,
    surfaceContainerHighest = OceanElevated,
    outline = OceanGlassBorder,
    outlineVariant = SubtleHairline,
    error = CrimsonAlert,
    onError = ObsidianAbyss,
    errorContainer = CrimsonContainer,
    onErrorContainer = CrimsonAlert
)

val RielzShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp)
)

@Composable
fun RielzGameBoostTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = RielzDarkColorScheme,
        typography = RielzTypography,
        shapes = RielzShapes,
        content = content
    )
}
