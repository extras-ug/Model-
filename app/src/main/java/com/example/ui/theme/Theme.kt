package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val VibeReelDarkColorScheme = darkColorScheme(
    primary = PulseCoral,
    onPrimary = CrispWhite,
    primaryContainer = PulseCoralContainer,
    onPrimaryContainer = CrispWhite,
    secondary = NeonCyan,
    onSecondary = ObsidianBlack,
    secondaryContainer = NeonCyanContainer,
    onSecondaryContainer = NeonCyan,
    tertiary = ElectricViolet,
    onTertiary = CrispWhite,
    background = ObsidianBlack,
    onBackground = CrispWhite,
    surface = ObsidianSurface,
    onSurface = CrispWhite,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = MistGray,
    outline = ObsidianOutline,
    outlineVariant = SubtleGray,
    error = ErrorRed,
    onError = CrispWhite,
)

val VibeReelShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun VibeReelTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = VibeReelDarkColorScheme,
        typography = VibeReelTypography,
        shapes = VibeReelShapes,
        content = content
    )
}
