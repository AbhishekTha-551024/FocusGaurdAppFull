package com.focusguard.app.domain.policy

import com.focusguard.app.domain.model.QuoteCategory
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProFeatureGatePolicyTest {

    @Test
    fun `only Productivity quote category is free while Saved and extra categories require Pro`() {
        assertFalse(ProFeatureGatePolicy.isQuoteCategoryPro(QuoteCategory.PRODUCTIVITY))
        assertTrue(ProFeatureGatePolicy.isQuoteCategoryPro(QuoteCategory.SAVED))
        assertTrue(ProFeatureGatePolicy.isQuoteCategoryPro(QuoteCategory.ALL))
        assertTrue(ProFeatureGatePolicy.isQuoteCategoryPro(QuoteCategory.INNER_PEACE))
        assertTrue(ProFeatureGatePolicy.isQuoteCategoryPro(QuoteCategory.HARD_TIMES))
    }

    @Test
    fun `free user with unmodified overlay settings does not require Pro to save`() {
        val requiresPro = ProFeatureGatePolicy.requiresProToSaveOverlay(
            isPro = false,
            hasCustomWallpaper = false,
            presetId = 0,
            dimAlpha = 0.55f,
            customMessage = "",
            dailyQuotesEnabled = false,
            dailyQuotesCategory = QuoteCategory.PRODUCTIVITY
        )
        assertFalse(requiresPro)
    }

    @Test
    fun `free user customizing wallpaper preset dim message or quotes requires Pro to save`() {
        assertTrue(
            ProFeatureGatePolicy.requiresProToSaveOverlay(
                isPro = false, hasCustomWallpaper = true, presetId = 0,
                dimAlpha = 0.55f, customMessage = "", dailyQuotesEnabled = false,
                dailyQuotesCategory = QuoteCategory.PRODUCTIVITY
            )
        )
        assertTrue(
            ProFeatureGatePolicy.requiresProToSaveOverlay(
                isPro = false, hasCustomWallpaper = false, presetId = 2,
                dimAlpha = 0.55f, customMessage = "", dailyQuotesEnabled = false,
                dailyQuotesCategory = QuoteCategory.PRODUCTIVITY
            )
        )
        assertTrue(
            ProFeatureGatePolicy.requiresProToSaveOverlay(
                isPro = false, hasCustomWallpaper = false, presetId = 0,
                dimAlpha = 0.75f, customMessage = "", dailyQuotesEnabled = false,
                dailyQuotesCategory = QuoteCategory.PRODUCTIVITY
            )
        )
        assertTrue(
            ProFeatureGatePolicy.requiresProToSaveOverlay(
                isPro = false, hasCustomWallpaper = false, presetId = 0,
                dimAlpha = 0.55f, customMessage = "Stay locked in", dailyQuotesEnabled = false,
                dailyQuotesCategory = QuoteCategory.PRODUCTIVITY
            )
        )
        assertTrue(
            ProFeatureGatePolicy.requiresProToSaveOverlay(
                isPro = false, hasCustomWallpaper = false, presetId = 0,
                dimAlpha = 0.55f, customMessage = "", dailyQuotesEnabled = true,
                dailyQuotesCategory = QuoteCategory.PRODUCTIVITY
            )
        )
    }

    @Test
    fun `pro user never hits paywall gate when saving overlay or quote categories`() {
        assertFalse(
            ProFeatureGatePolicy.requiresProToSaveOverlay(
                isPro = true, hasCustomWallpaper = true, presetId = 4,
                dimAlpha = 0.85f, customMessage = "Focus", dailyQuotesEnabled = true,
                dailyQuotesCategory = QuoteCategory.SAVED
            )
        )
        assertFalse(
            ProFeatureGatePolicy.requiresProForQuoteCategorySave(
                isPro = true, category = QuoteCategory.SAVED, dailyQuotesEnabled = true
            )
        )
    }

    @Test
    fun `free user saving Saved or extra quote category triggers Pro gate`() {
        assertTrue(
            ProFeatureGatePolicy.requiresProForQuoteCategorySave(
                isPro = false, category = QuoteCategory.SAVED, dailyQuotesEnabled = true
            )
        )
        assertTrue(
            ProFeatureGatePolicy.requiresProForQuoteCategorySave(
                isPro = false, category = QuoteCategory.INNER_PEACE, dailyQuotesEnabled = false
            )
        )
    }
}
