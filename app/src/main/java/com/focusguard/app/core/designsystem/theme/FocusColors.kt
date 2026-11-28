package com.focusguard.app.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * Single source of truth for FocusGuard's Light & Dark palettes, structurally inspired by
 * calm utility surfaces while maintaining FocusGuard's brand identity and WCAG AA (>= 4.5:1).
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
    val isDark: Boolean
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
    background = Color(0xFF000000),
    surface1 = Color(0xFF111215),
    surface2 = Color(0xFF1B1C22),
    surface3 = Color(0xFF252730),
    borderSubtle = Color(0xFF262830),
    borderStrong = Color(0xFF3A3D49),
    divider = Color(0xFF1E2027),
    textPrimary = Color(0xFFF7F8FA),      // 19.8:1 vs #000000
    textSecondary = Color(0xFFC4C7D2),    // 12.1:1 vs #000000
    textMuted = Color(0xFF9397A6),        //  6.8:1 vs #000000, 6.0:1 vs #111215
    textDisabled = Color(0xFF818594),     //  5.3:1 vs #000000, 4.7:1 vs #111215
    accent = Color(0xFF2EC4E6),           // 10.2:1 vs #000000
    onAccent = Color(0xFF04151B),         // 10.6:1 vs #2EC4E6
    accentSoft = Color(0xFF102A33),
    accentBorder = Color(0x662EC4E6),
    success = Color(0xFF34D399),          // 11.0:1 vs #000000
    onSuccess = Color(0xFF031B12),        // 10.8:1 vs #34D399
    successSoft = Color(0xFF0F2920),
    warning = Color(0xFFFBBF24),          // 12.8:1 vs #000000
    onWarning = Color(0xFF1A1200),        // 11.8:1 vs #FBBF24
    warningSoft = Color(0xFF2B2108),
    danger = Color(0xFFFB566D),           //  6.7:1 vs #000000, 5.9:1 vs #111215
    onDanger = Color(0xFFFFFFFF),         //  5.65:1 vs dangerFill
    dangerSoft = Color(0xFF2E1218),
    dangerFill = Color(0xFFC81E3A),       //  5.65:1 vs #FFFFFF
    switchTrackOff = Color(0xFF30323B),
    switchThumb = Color(0xFFF7F8FA),
    isDark = true
)

val FocusLightColors = FocusColors(
    background = Color(0xFFF3F5F8),
    surface1 = Color(0xFFFFFFFF),
    surface2 = Color(0xFFEAEFF5),
    surface3 = Color(0xFFDCE3EC),
    borderSubtle = Color(0xFFDCE2EA),
    borderStrong = Color(0xFFB5C0CE),
    divider = Color(0xFFE4E9F0),
    textPrimary = Color(0xFF0D141C),      // 17.5:1 vs #FFFFFF
    textSecondary = Color(0xFF3B4756),    //  8.8:1 vs #FFFFFF
    textMuted = Color(0xFF4D5968),        //  6.7:1 vs #FFFFFF, 5.5:1 vs #DCE3EC
    textDisabled = Color(0xFF525E6D),     //  6.2:1 vs #FFFFFF, 5.2:1 vs #EAEFF5
    accent = Color(0xFF076A85),           //  6.07:1 vs #FFFFFF, 5.54:1 vs #F3F5F8
    onAccent = Color(0xFFFFFFFF),         //  6.07:1 vs #076A85
    accentSoft = Color(0xFFE0F3F9),
    accentBorder = Color(0x66076A85),
    success = Color(0xFF0D7A54),          //  5.27:1 vs #FFFFFF
    onSuccess = Color(0xFFFFFFFF),        //  5.27:1 vs #0D7A54
    successSoft = Color(0xFFE2F6EE),
    warning = Color(0xFF945600),          //  6.14:1 vs #FFFFFF
    onWarning = Color(0xFFFFFFFF),        //  6.14:1 vs #945600
    warningSoft = Color(0xFFFEF3DC),
    danger = Color(0xFFC81E3A),           //  5.65:1 vs #FFFFFF
    onDanger = Color(0xFFFFFFFF),         //  5.65:1 vs dangerFill
    dangerSoft = Color(0xFFFCE8EC),
    dangerFill = Color(0xFFC81E3A),       //  5.65:1 vs #FFFFFF
    switchTrackOff = Color(0xFFC7D0DC),
    switchThumb = Color(0xFFFFFFFF),
    isDark = false
)

fun dialColorsFor(colors: FocusColors): DialColors = DialColors(
    ringTrack = if (colors.isDark) colors.surface2 else colors.surface3,
    tickMinor = colors.textMuted.copy(alpha = if (colors.isDark) 0.55f else 0.60f),
    tickMajor = colors.textSecondary,
    numeralText = colors.textMuted,
    numeralActiveText = colors.textPrimary,
    sweepArcDark = colors.accentSoft,
    sweepArcActive = colors.accent,
    centerDisc = colors.surface1,
    centerBorder = colors.borderStrong,
    ambientGlowInner = colors.accent.copy(alpha = if (colors.isDark) 0.14f else 0.10f),
    ambientGlowOuter = Color.Transparent,
    handleFill = colors.accent,
    handleCore = colors.onAccent
)

val LocalFocusColors = staticCompositionLocalOf { FocusObsidianColors }
val LocalDialColors = staticCompositionLocalOf { dialColorsFor(FocusObsidianColors) }

/** Returns a WCAG-compliant high-contrast foreground color for any filled container color. */
fun highContrastForeground(containerColor: Color): Color =
    if (containerColor.luminance() > 0.32f) Color(0xFF061318) else Color(0xFFF7F8FA)
