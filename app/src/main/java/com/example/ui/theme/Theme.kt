package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AppThemeMode

val LocalAppPalette = staticCompositionLocalOf { paletteForTheme(AppThemeMode.LIQUID_OBSIDIAN) }

val LiquidShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun MrYouTubeAutoTheme(
    themeMode: AppThemeMode = AppThemeMode.LIQUID_OBSIDIAN,
    content: @Composable () -> Unit,
) {
    val palette = paletteForTheme(themeMode)
    val scheme = darkColorScheme(
        primary = palette.primary,
        onPrimary = palette.voidBg,
        primaryContainer = palette.primary.copy(alpha = 0.25f),
        onPrimaryContainer = palette.textPrimary,
        secondary = palette.secondary,
        onSecondary = palette.textPrimary,
        secondaryContainer = palette.secondary.copy(alpha = 0.25f),
        onSecondaryContainer = palette.textPrimary,
        tertiary = palette.tertiary,
        onTertiary = palette.textPrimary,
        tertiaryContainer = palette.tertiary.copy(alpha = 0.25f),
        onTertiaryContainer = palette.textPrimary,
        background = palette.voidBg,
        onBackground = palette.textPrimary,
        surface = palette.surfaceBg,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.cardTop,
        onSurfaceVariant = palette.textSecondary,
        outline = GlassSurfaceStroke,
        error = ErrorRed,
        onError = palette.voidBg,
    )

    CompositionLocalProvider(LocalAppPalette provides palette) {
        MaterialTheme(
            colorScheme = scheme,
            typography = Typography,
            shapes = LiquidShapes,
            content = content,
        )
    }
}
