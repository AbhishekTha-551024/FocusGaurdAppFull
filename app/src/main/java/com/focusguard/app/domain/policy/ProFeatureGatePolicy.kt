package com.focusguard.app.domain.policy

import com.focusguard.app.domain.model.QuoteCategory

/**
 * Pure Kotlin policy deciding which overlay & Daily Quotes customizations require Pro.
 * Free users may test every option in Live Preview, while saving/persisting Pro options
 * opens the Paywall when `!isPro`.
 */
object ProFeatureGatePolicy {

    /** Free tier includes only the default Productivity category; Saved & all extra categories require Pro. */
    fun isQuoteCategoryPro(category: QuoteCategory): Boolean = category != QuoteCategory.PRODUCTIVITY

    /**
     * Returns true when persisting the requested overlay settings requires an active Pro subscription.
     */
    fun requiresProToSaveOverlay(
        isPro: Boolean,
        hasCustomWallpaper: Boolean,
        presetId: Int,
        dimAlpha: Float,
        customMessage: String,
        dailyQuotesEnabled: Boolean,
        dailyQuotesCategory: QuoteCategory,
        defaultDimAlpha: Float = 0.55f
    ): Boolean {
        if (isPro) return false
        if (hasCustomWallpaper) return true
        if (presetId != 0) return true
        if (kotlin.math.abs(dimAlpha - defaultDimAlpha) > 0.01f) return true
        if (customMessage.isNotBlank()) return true
        if (dailyQuotesEnabled) return true
        if (isQuoteCategoryPro(dailyQuotesCategory)) return true
        return false
    }

    /** Returns true if applying or saving a Daily Quotes category change requires Pro. */
    fun requiresProForQuoteCategorySave(
        isPro: Boolean,
        category: QuoteCategory,
        dailyQuotesEnabled: Boolean
    ): Boolean = !isPro && (dailyQuotesEnabled || isQuoteCategoryPro(category))
}
