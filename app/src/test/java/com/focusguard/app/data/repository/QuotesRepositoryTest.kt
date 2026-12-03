package com.focusguard.app.data.repository

import com.focusguard.app.domain.model.QuoteCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class QuotesRepositoryTest {

    @Test
    fun `every content category has at least 15 curated quotes`() {
        val repo = QuotesRepository()
        val contentCategories = QuoteCategory.entries.filter {
            it != QuoteCategory.ALL && it != QuoteCategory.SAVED
        }
        contentCategories.forEach { category ->
            val quotes = repo.getQuotesForCategory(category, emptySet())
            assertTrue(
                "Expected >= 15 quotes for ${category.displayName}, got ${quotes.size}",
                quotes.size >= 15
            )
            assertTrue(quotes.all { it.category == category && it.text.isNotBlank() })
        }
    }

    @Test
    fun `all category returns full curated bundle and saved filters by savedIds`() {
        val repo = QuotesRepository()
        val all = repo.getQuotesForCategory(QuoteCategory.ALL, emptySet())
        assertTrue(all.size >= 105)

        val savedIds = setOf(all[0].id, all[5].id)
        val saved = repo.getQuotesForCategory(QuoteCategory.SAVED, savedIds)
        assertEquals(2, saved.size)
        assertEquals(savedIds, saved.map { it.id }.toSet())
    }

    @Test
    fun `pickNextQuote never repeats consecutive quote in multi-item pool`() {
        val repo = QuotesRepository()
        val random = Random(42)
        var previousId: String? = null
        repeat(40) {
            val next = repo.pickNextQuote(
                category = QuoteCategory.PRODUCTIVITY,
                savedIds = emptySet(),
                random = random
            )
            if (previousId != null) {
                assertNotEquals("Consecutive quote repeated: $previousId", previousId, next.id)
            }
            previousId = next.id
        }
    }

    @Test
    fun `pickNextQuote falls back to All when Saved is empty`() {
        val repo = QuotesRepository()
        val quote = repo.pickNextQuote(QuoteCategory.SAVED, emptySet())
        assertTrue(quote.text.isNotBlank())
    }
}
