package com.focusguard.app.domain.policy

/**
 * Pure Kotlin policy governing custom overlay messages:
 * length limits, sanitization, validation, and suggested reflection prompts.
 * Strictly local: custom text must never be logged or leaked.
 */
object OverlayMessagePolicy {
    const val MAX_LENGTH = 120
    const val MIN_LENGTH = 2

    val SUGGESTED_CHIPS: List<String> = listOf(
        "Is this worth breaking your focus?",
        "Take a deep breath and return to what matters.",
        "Your future self will thank you for closing this.",
        "Stay disciplined. One moment of patience wins.",
        "Pause and reflect: why did you open this?"
    )

    sealed interface Result {
        data object Valid : Result
        data class TooShort(val min: Int, val actual: Int) : Result
        data class TooLong(val max: Int, val actual: Int) : Result
        data object Blank : Result
    }

    fun validate(input: String): Result {
        val trimmed = input.trim()
        return when {
            trimmed.isEmpty() -> Result.Blank
            trimmed.length < MIN_LENGTH -> Result.TooShort(MIN_LENGTH, trimmed.length)
            trimmed.length > MAX_LENGTH -> Result.TooLong(MAX_LENGTH, trimmed.length)
            else -> Result.Valid
        }
    }

    fun sanitize(input: String): String {
        return input.trim().take(MAX_LENGTH)
    }
}
