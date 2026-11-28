package com.focusguard.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeModeTest {

    @Test
    fun `resolveIsDark follows system in SYSTEM mode and overrides in LIGHT or DARK`() {
        assertTrue(ThemeMode.SYSTEM.resolveIsDark(isSystemInDark = true))
        assertFalse(ThemeMode.SYSTEM.resolveIsDark(isSystemInDark = false))

        assertFalse(ThemeMode.LIGHT.resolveIsDark(isSystemInDark = true))
        assertFalse(ThemeMode.LIGHT.resolveIsDark(isSystemInDark = false))

        assertTrue(ThemeMode.DARK.resolveIsDark(isSystemInDark = true))
        assertTrue(ThemeMode.DARK.resolveIsDark(isSystemInDark = false))
    }

    @Test
    fun `fromStorageKey parses known values and falls back safely to SYSTEM`() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorageKey("system"))
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromStorageKey("light"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromStorageKey("DARK"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorageKey(null))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorageKey("unknown"))
    }
}
