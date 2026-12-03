package com.focusguard.app.domain.model

/**
 * Categories for Daily Quotes & Affirmations on the block overlay.
 * Pure Kotlin — zero Android dependencies.
 */
enum class QuoteCategory(
    val id: String,
    val displayName: String
) {
    ALL("all", "All"),
    SAVED("saved", "Saved"),
    POSITIVITY("positivity", "Positivity"),
    PRODUCTIVITY("productivity", "Productivity"),
    INNER_PEACE("inner_peace", "Inner Peace"),
    RELATIONSHIPS("relationships", "Relationships"),
    HARD_TIMES("hard_times", "Hard times"),
    HEALTH_FITNESS("health_fitness", "Health & Fitness"),
    RELIGION("religion", "Religion");

    companion object {
        fun fromId(raw: String?): QuoteCategory =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: PRODUCTIVITY
    }
}

/**
 * Immutable quote item for the block overlay.
 */
data class DailyQuote(
    val id: String,
    val text: String,
    val category: QuoteCategory
)
