package com.focusguard.app.domain.policy

import com.focusguard.app.domain.repository.UninstallProtectionStateProvider
import com.focusguard.app.domain.usecase.ShouldBlockBatteryRestrictionUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryRestrictionPolicyTest {

    @Test
    fun `policy table covers protection, session, grace, teardown, screen, and click`() {
        data class Case(
            val protectionEnabled: Boolean,
            val timedLockExpired: Boolean,
            val sessionActive: Boolean,
            val authorizedTeardown: Boolean,
            val withinGrace: Boolean,
            val batteryScreen: Boolean,
            val restrictClick: Boolean,
            val expectBlock: Boolean
        )

        val cases = listOf(
            // Protection ON + FocusGuard battery screen + Restricted clicked -> Block
            Case(true, false, false, false, false, true, true, true),
            // Deep Focus session active -> Block
            Case(false, false, true, false, false, true, true, true),
            // Expired lock with no session -> Allow
            Case(true, true, false, false, false, true, true, false),
            // Protection OFF and no session -> Allow
            Case(false, false, false, false, false, true, true, false),
            // Authorized teardown -> Allow
            Case(true, false, true, true, false, true, true, false),
            // Onboarding / grace window -> Allow
            Case(true, false, false, false, true, true, true, false),
            // Not FocusGuard battery screen -> Allow
            Case(true, false, true, false, false, false, true, false),
            // Clicking Unrestricted or Optimized (not Restricted) -> Allow
            Case(true, false, true, false, false, true, false, false)
        )

        cases.forEach { c ->
            val decision = BatteryRestrictionPolicy.evaluate(
                isUninstallProtectionEnabled = c.protectionEnabled,
                isTimedLockExpired = c.timedLockExpired,
                isDeepFocusSessionActive = c.sessionActive,
                isAuthorizedTeardown = c.authorizedTeardown,
                isWithinOnboardingOrActivationGrace = c.withinGrace,
                isFocusGuardBatteryScreen = c.batteryScreen,
                isRestrictActionClicked = c.restrictClick
            )
            if (c.expectBlock) {
                assertTrue("Expected Block for $c", decision is BatteryRestrictionDecision.Block)
            } else {
                assertEquals("Expected Allow for $c", BatteryRestrictionDecision.Allow, decision)
            }
        }
    }

    @Test
    fun `use case reads protection snapshot and respects grace and teardown`() {
        val provider = object : UninstallProtectionStateProvider {
            var snapshot = UninstallProtectionSnapshot(isEnabled = true, isTimedLockExpired = false)
            override fun currentUninstallProtectionState() = snapshot
        }
        val useCase = ShouldBlockBatteryRestrictionUseCase(provider)

        assertTrue(
            useCase(
                isDeepFocusSessionActive = false,
                isAuthorizedTeardown = false,
                isWithinOnboardingOrActivationGrace = false,
                isFocusGuardBatteryScreen = true,
                isRestrictActionClicked = true
            ) is BatteryRestrictionDecision.Block
        )
        assertEquals(
            BatteryRestrictionDecision.Allow,
            useCase(
                isDeepFocusSessionActive = false,
                isAuthorizedTeardown = false,
                isWithinOnboardingOrActivationGrace = true,
                isFocusGuardBatteryScreen = true,
                isRestrictActionClicked = true
            )
        )
    }

    @Test
    fun `debounce suppresses repeat blocks inside transition window`() {
        assertTrue(BatteryRestrictionPolicy.isBlockDue(0L, 1_000L, 1_500L))
        assertFalse(BatteryRestrictionPolicy.isBlockDue(1_000L, 2_000L, 1_500L))
        assertTrue(BatteryRestrictionPolicy.isBlockDue(1_000L, 2_500L, 1_500L))
    }
}
