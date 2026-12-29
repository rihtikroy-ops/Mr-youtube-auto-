package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.data.preferences.AppThemeMode

// Deep Liquid Obsidian Baseline Tokens (kept for compatibility across all screens)
val VoidBlack = Color(0xFF04060D)
val ObsidianSurface = Color(0xFF090D1A)
val GlassSurface = Color(0x9911182C)
val GlassSurfaceElevated = Color(0xB8162038)
val GlassSurfaceStroke = Color(0x40FFFFFF)

// Neon Liquid Edge Accents
val NeonCyan = Color(0xFF00F5FF)
val NeonCyanDim = Color(0x4000F5FF)
val NeonCrimson = Color(0xFFFF2A6D)
val NeonCrimsonDim = Color(0x40FF2A6D)
val NeonViolet = Color(0xFFA855F7)
val NeonVioletDim = Color(0x40A855F7)
val NeonMint = Color(0xFF00FFA3)
val NeonAmber = Color(0xFFFFC857)

// Crisp High-Contrast Text Colors
val TextPrimary = Color(0xFFF3F6FF)
val TextSecondary = Color(0xFFA3B1D1)
val TextMuted = Color(0xFF6B7B9E)

// Semantic
val ErrorRed = Color(0xFFFF4D6D)
val SuccessMint = Color(0xFF00F0A0)
val WarningAmber = Color(0xFFFFBE3B)

@Immutable
data class AppThemePalette(
    val mode: AppThemeMode,
    val voidBg: Color,
    val surfaceBg: Color,
    val cardTop: Color,
    val cardMid: Color,
    val cardBot: Color,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val mint: Color,
    val amber: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val bgWashTop: Color,
    val bgWashMid: Color,
    val bgWashBot: Color,
    val isTerminalGrid: Boolean = false,
)

fun paletteForTheme(mode: AppThemeMode): AppThemePalette = when (mode) {
    AppThemeMode.LIQUID_OBSIDIAN -> AppThemePalette(
        mode = mode,
        voidBg = Color(0xFF04060D),
        surfaceBg = Color(0xFF090D1A),
        cardTop = Color(0xFF0E162B),
        cardMid = Color(0xFF090E1D),
        cardBot = Color(0xFF140D22),
        primary = Color(0xFF00F5FF),
        secondary = Color(0xFFFF2A6D),
        tertiary = Color(0xFFA855F7),
        mint = Color(0xFF00FFA3),
        amber = Color(0xFFFFC857),
        textPrimary = Color(0xFFF3F6FF),
        textSecondary = Color(0xFFA3B1D1),
        textMuted = Color(0xFF6B7B9E),
        bgWashTop = Color(0xFF04060F),
        bgWashMid = Color(0xFF080B18),
        bgWashBot = Color(0xFF05040E),
        isTerminalGrid = false,
    )

    AppThemeMode.HACKER_MATRIX -> AppThemePalette(
        mode = mode,
        voidBg = Color(0xFF010502),
        surfaceBg = Color(0xFF040C06),
        cardTop = Color(0xFF06180B),
        cardMid = Color(0xFF030E06),
        cardBot = Color(0xFF081F0E),
        primary = Color(0xFF00FF41),      // Matrix Phosphor Green
        secondary = Color(0xFF00E5A8),    // Cyber Terminal Teal
        tertiary = Color(0xFF39FF14),     // Acid Lime
        mint = Color(0xFF00FF88),
        amber = Color(0xFFFFB000),        // CRT Amber alert
        textPrimary = Color(0xFFE6FFE9),
        textSecondary = Color(0xFF9FE8AF),
        textMuted = Color(0xFF4F9B62),
        bgWashTop = Color(0xFF010402),
        bgWashMid = Color(0xFF031006),
        bgWashBot = Color(0xFF010603),
        isTerminalGrid = true,
    )

    AppThemeMode.CYBER_SYNTHWAVE -> AppThemePalette(
        mode = mode,
        voidBg = Color(0xFF090314),
        surfaceBg = Color(0xFF130724),
        cardTop = Color(0xFF1D0B33),
        cardMid = Color(0xFF120624),
        cardBot = Color(0xFF24092C),
        primary = Color(0xFFFF2E93),      // Electric Magenta
        secondary = Color(0xFF00F5FF),    // Laser Cyan
        tertiary = Color(0xFFB5179E),     // Synth Violet
        mint = Color(0xFF00FFA3),
        amber = Color(0xFFFFB703),
        textPrimary = Color(0xFFFDF2FF),
        textSecondary = Color(0xFFD0B2E8),
        textMuted = Color(0xFF8B6BA8),
        bgWashTop = Color(0xFF090314),
        bgWashMid = Color(0xFF14072B),
        bgWashBot = Color(0xFF0B0418),
        isTerminalGrid = false,
    )

    AppThemeMode.STEALTH_GOLD -> AppThemePalette(
        mode = mode,
        voidBg = Color(0xFF07080B),
        surfaceBg = Color(0xFF101218),
        cardTop = Color(0xFF181A22),
        cardMid = Color(0xFF101218),
        cardBot = Color(0xFF1C170F),
        primary = Color(0xFFFFD166),      // Champagne Gold
        secondary = Color(0xFF8ECAE6),    // Platinum Ice
        tertiary = Color(0xFFE09F3E),     // Bronze Amber
        mint = Color(0xFF06D6A0),
        amber = Color(0xFFFFD166),
        textPrimary = Color(0xFFFAF8F2),
        textSecondary = Color(0xFFC5C0B4),
        textMuted = Color(0xFF807B70),
        bgWashTop = Color(0xFF07080B),
        bgWashMid = Color(0xFF101219),
        bgWashBot = Color(0xFF0B0A08),
        isTerminalGrid = false,
    )
}
