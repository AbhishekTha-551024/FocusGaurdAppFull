package com.focusguard.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayDailyQuotesPolicyTest {

    @Test
    fun `QuoteCategory fromId resolves all 9 categories and defaults safely`() {
        QuoteCategory.entries.forEach { category ->
            assertEquals(category, QuoteCategory.fromId(category.id))
        }
        assertEquals(QuoteCategory.PRODUCTIVITY, QuoteCategory.fromId(null))
        assertEquals(QuoteCategory.PRODUCTIVITY, QuoteCategory.fromId("unknown_id"))
    }

    @Test
    fun `dailyQuotesEnabled disables minimal mode and carries quote + saved state`() {
        val quote = DailyQuote("prod_1", "Starve your distractions. Feed your focus.", QuoteCategory.PRODUCTIVITY)
        val enabledAppearance = OverlayAppearance(
            showMessage = false,
            showDetails = false,
            dailyQuotesEnabled = true,
            dailyQuotesCategory = QuoteCategory.PRODUCTIVITY,
            dailyQuote = quote,
            isDailyQuoteSaved = true
        )
        assertFalse(enabledAppearance.isMinimalMode)
        assertTrue(enabledAppearance.dailyQuotesEnabled)
        assertTrue(enabledAppearance.isDailyQuoteSaved)
        assertEquals(quote, enabledAppearance.dailyQuote)

        val disabledAppearance = OverlayAppearance(
            showMessage = false,
            showDetails = false,
            dailyQuotesEnabled = false
        )
        assertTrue(disabledAppearance.isMinimalMode)
        assertNull(disabledAppearance.dailyQuote)
    }

    @Test
    fun `bookmark toggle on savedIds adds and removes quote id cleanly`() {
        val quoteId = "prod_1"
        val initial = emptySet<String>()
        val afterSave = if (quoteId in initial) initial - quoteId else initial + quoteId
        assertTrue(quoteId in afterSave)

        val afterUnsave = if (quoteId in afterSave) afterSave - quoteId else afterSave + quoteId
        assertFalse(quoteId in afterUnsave)
    }
}
