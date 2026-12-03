package com.focusguard.app.domain.model

/**
 * Single source of truth for the overlay's visual configuration:
 * controls block message visibility, detailed rationale visibility,
 * custom reflection quote, preset/wallpaper references, and scrim dimming.
 * Pure Kotlin — zero Android dependencies.
 */
data class OverlayAppearance(
    val showMessage: Boolean = true,
    val showDetails: Boolean = true,
    val customMessage: String? = null,
    val wallpaperPath: String? = null,
    val dimAlpha: Float = 0.55f,
    val presetId: Int = 0,
    val dailyQuotesEnabled: Boolean = false,
    val dailyQuotesCategory: QuoteCategory = QuoteCategory.PRODUCTIVITY,
    val dailyQuote: DailyQuote? = null,
    val isDailyQuoteSaved: Boolean = false
) {
    val hasCustomWallpaper: Boolean
        get() = !wallpaperPath.isNullOrBlank()

    val isMinimalMode: Boolean
        get() = !dailyQuotesEnabled && !showMessage && !showDetails && customMessage.isNullOrBlank()

    fun sanitizedCustomMessage(): String? {
        val clean = customMessage?.trim().orEmpty()
        return clean.ifBlank { null }
    }
}
