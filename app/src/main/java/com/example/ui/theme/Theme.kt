package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LiquidHorrorDarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = VoidBlack,
    primaryContainer = NeonCyanDim,
    onPrimaryContainer = TextPrimary,
    secondary = NeonCrimson,
    onSecondary = TextPrimary,
    secondaryContainer = NeonCrimsonDim,
    onSecondaryContainer = TextPrimary,
    tertiary = NeonViolet,
    onTertiary = TextPrimary,
    tertiaryContainer = NeonVioletDim,
    onTertiaryContainer = TextPrimary,
    background = VoidBlack,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = GlassSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = GlassSurfaceStroke,
    error = ErrorRed,
    onError = VoidBlack,
)

val LiquidShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun MrYouTubeAutoTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = LiquidHorrorDarkColorScheme,
        typography = Typography,
        shapes = LiquidShapes,
        content = content,
    )
}
