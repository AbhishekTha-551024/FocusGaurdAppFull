package com.focusguard.app.domain.policy

import com.focusguard.app.domain.repository.UninstallProtectionStateProvider
import com.focusguard.app.domain.usecase.ShouldBlockDateTimeSettingsUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DateTimeSettingsPolicyTest {

    @Test
    fun `policy table covers protection, timed lock, session, auto time, teardown, and non-datetime screen`() {
        data class Case(
            val protectionEnabled: Boolean,
            val timedLockExpired: Boolean,
            val sessionActive: Boolean,
            val autoTime: Boolean,
            val authorizedTeardown: Boolean,
            val dateTimeScreen: Boolean,
            val expectBlock: Boolean
        )

        val cases = listOf(
            // Protection ON + auto time ON + DateTime screen -> Block
            Case(true, false, false, true, false, true, true),
            // Deep Focus session active (even if uninstall protection OFF) + auto time ON -> Block
            Case(false, false, true, true, false, true, true),
            // Expired timed lock with no Deep Focus session -> Allow
            Case(true, true, false, true, false, true, false),
            // Expired timed lock WITH active Deep Focus session -> Block
            Case(true, true, true, true, false, true, true),
            // Protection OFF and no session -> Allow
            Case(false, false, false, true, false, true, false),
            // Automatic date & time OFF (user must be able to turn it back ON) -> Allow
            Case(true, false, false, false, false, true, false),
            Case(true, false, true, false, false, true, false),
            // Authorized teardown active -> Allow
            Case(true, false, true, true, true, true, false),
            // Not a Date & time screen -> Allow
            Case(true, false, true, true, false, false, false)
        )

        cases.forEach { c ->
            val decision = DateTimeSettingsPolicy.evaluate(
                isUninstallProtectionEnabled = c.protectionEnabled,
                isTimedLockExpired = c.timedLockExpired,
                isDeepFocusSessionActive = c.sessionActive,
                isAutoTimeEnabled = c.autoTime,
                isAuthorizedTeardown = c.authorizedTeardown,
                isDateTimeScreen = c.dateTimeScreen
            )
            if (c.expectBlock) {
                assertTrue("Expected Block for $c", decision is DateTimeSettingsDecision.Block)
            } else {
                assertEquals("Expected Allow for $c", DateTimeSettingsDecision.Allow, decision)
            }
        }
    }

    @Test
    fun `use case reads protection snapshot and respects auto time and teardown`() {
        val provider = object : UninstallProtectionStateProvider {
            var snapshot = UninstallProtectionSnapshot(isEnabled = true, isTimedLockExpired = false)
            override fun currentUninstallProtectionState(): UninstallProtectionSnapshot = snapshot
        }
        val useCase = ShouldBlockDateTimeSettingsUseCase(provider)

        assertTrue(
            useCase(
                isDeepFocusSessionActive = false,
                isAutoTimeEnabled = true,
                isAuthorizedTeardown = false,
                isDateTimeScreen = true
            ) is DateTimeSettingsDecision.Block
        )
        assertEquals(
            DateTimeSettingsDecision.Allow,
            useCase(
                isDeepFocusSessionActive = false,
                isAutoTimeEnabled = false,
                isAuthorizedTeardown = false,
                isDateTimeScreen = true
            )
        )
        provider.snapshot = UninstallProtectionSnapshot(isEnabled = false, isTimedLockExpired = false)
        assertEquals(
            DateTimeSettingsDecision.Allow,
            useCase(
                isDeepFocusSessionActive = false,
                isAutoTimeEnabled = true,
                isAuthorizedTeardown = false,
                isDateTimeScreen = true
            )
        )
    }

    @Test
    fun `debounce suppresses repeat blocks inside transition window`() {
        assertTrue(DateTimeSettingsPolicy.isBlockDue(0L, 1_000L, 1_500L))
        assertFalse(DateTimeSettingsPolicy.isBlockDue(1_000L, 2_000L, 1_500L))
        assertTrue(DateTimeSettingsPolicy.isBlockDue(1_000L, 2_500L, 1_500L))
    }
}
