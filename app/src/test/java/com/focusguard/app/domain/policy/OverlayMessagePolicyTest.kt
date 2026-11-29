package com.focusguard.app.domain.policy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayMessagePolicyTest {

    @Test
    fun blankInputReturnsBlank() {
        assertEquals(OverlayMessagePolicy.Result.Blank, OverlayMessagePolicy.validate(""))
        assertEquals(OverlayMessagePolicy.Result.Blank, OverlayMessagePolicy.validate("   \n\t  "))
    }

    @Test
    fun shortInputReturnsTooShort() {
        val result = OverlayMessagePolicy.validate("A")
        assertTrue(result is OverlayMessagePolicy.Result.TooShort)
        assertEquals(OverlayMessagePolicy.MIN_LENGTH, (result as OverlayMessagePolicy.Result.TooShort).min)
        assertEquals(1, result.actual)
    }

    @Test
    fun longInputReturnsTooLong() {
        val tooLong = "x".repeat(OverlayMessagePolicy.MAX_LENGTH + 1)
        val result = OverlayMessagePolicy.validate(tooLong)
        assertTrue(result is OverlayMessagePolicy.Result.TooLong)
        assertEquals(OverlayMessagePolicy.MAX_LENGTH, (result as OverlayMessagePolicy.Result.TooLong).max)
        assertEquals(OverlayMessagePolicy.MAX_LENGTH + 1, result.actual)
    }

    @Test
    fun validInputAtBoundariesPasses() {
        assertEquals(OverlayMessagePolicy.Result.Valid, OverlayMessagePolicy.validate("Ok"))
        val maxBoundary = "a".repeat(OverlayMessagePolicy.MAX_LENGTH)
        assertEquals(OverlayMessagePolicy.Result.Valid, OverlayMessagePolicy.validate(maxBoundary))
    }

    @Test
    fun sanitizeTrimsAndTruncatesToMaxLength() {
        val dirty = "  " + "b".repeat(OverlayMessagePolicy.MAX_LENGTH + 10) + "  "
        val sanitized = OverlayMessagePolicy.sanitize(dirty)
        assertEquals(OverlayMessagePolicy.MAX_LENGTH, sanitized.length)
        assertTrue(sanitized.all { it == 'b' })
    }

    @Test
    fun suggestedChipsAreAllValid() {
        assertTrue(OverlayMessagePolicy.SUGGESTED_CHIPS.isNotEmpty())
        OverlayMessagePolicy.SUGGESTED_CHIPS.forEach { chip ->
            assertEquals("Chip '$chip' must be valid", OverlayMessagePolicy.Result.Valid, OverlayMessagePolicy.validate(chip))
        }
    }
}
