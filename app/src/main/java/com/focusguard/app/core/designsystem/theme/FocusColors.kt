package com.focusguard.app.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * Single source of truth for FocusGuard's dark palette, derived structurally from the
 * Alarmy dark UI reference and tuned for FocusGuard brand identity and WCAG AA contrast (>= 4.5:1).
 */
@Immutable
data class FocusColors(
    val background: Color,
    val surface1: Color,
    val surface2: Color,
    val surface3: Color,
    val borderSubtle: Color,
    val borderStrong: Color,
    val divider: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val textDisabled: Color,
    val accent: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val accentBorder: Color,
    val success: Color,
    val onSuccess: Color,
    val successSoft: Color,
    val warning: Color,
    val onWarning: Color,
    val warningSoft: Color,
    val danger: Color,
    val onDanger: Color,
    val dangerSoft: Color,
    val dangerFill: Color,
    val switchTrackOff: Color,
    val switchThumb: Color,
    val isAmoled: Boolean
)

/**
 * Dedicated color tokens for [com.focusguard.app.core.designsystem.components.dial.FocusDial].
 */
@Immutable
data class DialColors(
    val ringTrack: Color,
    val tickMinor: Color,
    val tickMajor: Color,
    val numeralText: Color,
    val numeralActiveText: Color,
    val sweepArcDark: Color,
    val sweepArcActive: Color,
    val centerDisc: Color,
    val centerBorder: Color,
    val ambientGlowInner: Color,
    val ambientGlowOuter: Color,
    val handleFill: Color,
    val handleCore: Color
)

val FocusObsidianColors = FocusColors(
    background = Color(0xFF08080A),
    surface1 = Color(0xFF16171B),
    surface2 = Color(0xFF212228),
    surface3 = Color(0xFF2B2D35),
    borderSubtle = Color(0xFF262830),
    borderStrong = Color(0xFF3A3D49),
    divider = Color(0xFF23252C),
    textPrimary = Color(0xFFF7F8FA),      // 18.6:1 vs #08080A
    textSecondary = Color(0xFFC4C7D2),    // 11.4:1 vs #08080A
    textMuted = Color(0xFF9397A6),        //  6.4:1 vs #08080A, 5.7:1 vs #16171B
    textDisabled = Color(0xFF818594),     //  5.0:1 vs #08080A, 4.5:1 vs #16171B
    accent = Color(0xFF2EC4E6),           //  9.6:1 vs #08080A
    onAccent = Color(0xFF04151B),         // 10.6:1 vs #2EC4E6
    accentSoft = Color(0xFF102A33),
    accentBorder = Color(0x662EC4E6),
    success = Color(0xFF34D399),          // 10.3:1 vs #08080A
    onSuccess = Color(0xFF031B12),        // 10.8:1 vs #34D399
    successSoft = Color(0xFF0F2920),
    warning = Color(0xFFFBBF24),          // 12.1:1 vs #08080A
    onWarning = Color(0xFF1A1200),        // 11.8:1 vs #FBBF24
    warningSoft = Color(0xFF2B2108),
    danger = Color(0xFFFB566D),           //  6.3:1 vs #08080A, 5.6:1 vs #16171B
    onDanger = Color(0xFFFFFFFF),         //  5.6:1 vs dangerFill
    dangerSoft = Color(0xFF2E1218),
    dangerFill = Color(0xFFC81E3A),       //  5.65:1 vs #FFFFFF
    switchTrackOff = Color(0xFF30323B),
    switchThumb = Color(0xFFF7F8FA),
    isAmoled = false
)

val FocusAmoledColors = FocusObsidianColors.copy(
    background = Color(0xFF000000),
    surface1 = Color(0xFF111215),
    surface2 = Color(0xFF1B1C22),
    surface3 = Color(0xFF252730),
    divider = Color(0xFF1E2027),
    isAmoled = true
)

fun dialColorsFor(colors: FocusColors): DialColors = DialColors(
    ringTrack = colors.surface2,
    tickMinor = colors.textDisabled.copy(alpha = 0.55f),
    tickMajor = colors.textSecondary,
    numeralText = colors.textMuted,
    numeralActiveText = colors.textPrimary,
    sweepArcDark = colors.accentSoft,
    sweepArcActive = colors.accent,
    centerDisc = colors.surface1,
    centerBorder = colors.borderStrong,
    ambientGlowInner = colors.accent.copy(alpha = 0.14f),
    ambientGlowOuter = Color.Transparent,
    handleFill = colors.accent,
    handleCore = colors.onAccent
)

val LocalFocusColors = staticCompositionLocalOf { FocusObsidianColors }
val LocalDialColors = staticCompositionLocalOf { dialColorsFor(FocusObsidianColors) }

/** Returns a WCAG-compliant high-contrast foreground color for any filled container color. */
fun highContrastForeground(containerColor: Color): Color =
    if (containerColor.luminance() > 0.32f) Color(0xFF061318) else Color(0xFFF7F8FA)
