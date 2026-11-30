package com.focusguard.app.domain.policy

/**
 * Pure Kotlin policy governing custom overlay messages:
 * length limits, sanitization, and validation.
 * Strictly local: custom text must never be logged or leaked.
 */
object OverlayMessagePolicy {
    const val MAX_LENGTH = 120
    const val MIN_LENGTH = 2

    sealed interface Result {
        data object Valid : Result
        data class TooShort(val min: Int, val actual: Int) : Result
        data class TooLong(val max: Int, val actual: Int) : Result
        data object Blank : Result
    }

    fun validate(input: String): Result {
        val trimmed = input.trim()
        val length = characterCount(trimmed)
        return when {
            trimmed.isEmpty() -> Result.Blank
            length < MIN_LENGTH -> Result.TooShort(MIN_LENGTH, length)
            length > MAX_LENGTH -> Result.TooLong(MAX_LENGTH, length)
            else -> Result.Valid
        }
    }

    fun sanitize(input: String): String {
        val trimmed = input.trim()
        if (characterCount(trimmed) <= MAX_LENGTH) return trimmed
        return trimmed.substring(0, trimmed.offsetByCodePoints(0, MAX_LENGTH))
    }

    fun characterCount(input: String): Int = input.codePointCount(0, input.length)
}
