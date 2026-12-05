package com.focusguard.app.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/**
 * Fixed palette for FocusGuard Pro surfaces (crown badges, Pro benefits and checkout screens).
 * Pro screens are always rendered on the dark AMOLED canvas, independent of the app theme.
 * Text contrast vs [canvas]: textPrimary 18.9:1, textSecondary 10.0:1, textMuted 5.6:1.
 */
object ProPalette {
    val canvas = Color(0xFF0E0E10)
    val card = Color(0xFF1A1A1F)
    val cardRaised = Color(0xFF222228)
    val cardBorder = Color(0xFF2E2E36)
    val textPrimary = Color(0xFFF7F7F9)
    val textSecondary = Color(0xFFC2C2CC)
    val textMuted = Color(0xFF8E8E9A)
    val gold = Color(0xFFF5B82E)
    val goldDeep = Color(0xFFC98A12)
    val goldGlow = Color(0x33F5B82E)
    val coral = Color(0xFFF43F5E)
    val coralDeep = Color(0xFFE11D48)
    val coralGlow = Color(0x40F43F5E)
    val onCoral = Color(0xFFFFFFFF)
    val trialGreen = Color(0xFF4ADE80)
    val trialGreenSoft = Color(0x264ADE80)
    val pillDark = Color(0xFF3A3A44)
}
