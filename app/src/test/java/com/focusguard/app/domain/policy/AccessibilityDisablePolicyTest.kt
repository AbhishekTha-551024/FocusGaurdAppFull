package com.focusguard.app.domain.policy

import com.focusguard.app.domain.repository.UninstallProtectionStateProvider
import com.focusguard.app.domain.usecase.ShouldBlockAccessibilityDetailAccessUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessibilityDisablePolicyTest {

    private class FakeStateProvider(
        private var snapshot: UninstallProtectionSnapshot
    ) : UninstallProtectionStateProvider {
        override fun currentUninstallProtectionState(): UninstallProtectionSnapshot = snapshot
    }

    @Test
    fun blocks_whenProtectionOnAccessibilityOnAndDetailScreenOpen() {
        val useCase = ShouldBlockAccessibilityDetailAccessUseCase(
            FakeStateProvider(UninstallProtectionSnapshot(isEnabled = true, isTimedLockExpired = false))
        )

        val decision = useCase(
            isFocusGuardAccessibilityEnabled = true,
            isFocusGuardServiceDetailScreen = true,
            isAuthorizedTeardown = false,
            isWithinOnboardingOrActivationGrace = false
        )

        assertTrue(decision is AccessibilityDisableDecision.Block)
    }

    @Test
    fun alwaysAllows_whenAccessibilityIsOff() {
        val useCase = ShouldBlockAccessibilityDetailAccessUseCase(
            FakeStateProvider(UninstallProtectionSnapshot(isEnabled = true, isTimedLockExpired = false))
        )

        val decision = useCase(
            isFocusGuardAccessibilityEnabled = false,
            isFocusGuardServiceDetailScreen = true,
            isAuthorizedTeardown = false,
            isWithinOnboardingOrActivationGrace = false
        )

        assertEquals(AccessibilityDisableDecision.Allow, decision)
    }

    @Test
    fun allows_whenProtectionIsOff() {
        val useCase = ShouldBlockAccessibilityDetailAccessUseCase(
            FakeStateProvider(UninstallProtectionSnapshot(isEnabled = false, isTimedLockExpired = false))
        )

        val decision = useCase(
            isFocusGuardAccessibilityEnabled = true,
            isFocusGuardServiceDetailScreen = true,
            isAuthorizedTeardown = false,
            isWithinOnboardingOrActivationGrace = false
        )

        assertEquals(AccessibilityDisableDecision.Allow, decision)
    }

    @Test
    fun allows_whenTimedLockExpired() {
        val useCase = ShouldBlockAccessibilityDetailAccessUseCase(
            FakeStateProvider(UninstallProtectionSnapshot(isEnabled = true, isTimedLockExpired = true))
        )

        val decision = useCase(
            isFocusGuardAccessibilityEnabled = true,
            isFocusGuardServiceDetailScreen = true,
            isAuthorizedTeardown = false,
            isWithinOnboardingOrActivationGrace = false
        )

        assertEquals(AccessibilityDisableDecision.Allow, decision)
    }

    @Test
    fun allows_whenAuthorizedTeardownIsActive() {
        val useCase = ShouldBlockAccessibilityDetailAccessUseCase(
            FakeStateProvider(UninstallProtectionSnapshot(isEnabled = true, isTimedLockExpired = false))
        )

        val decision = useCase(
            isFocusGuardAccessibilityEnabled = true,
            isFocusGuardServiceDetailScreen = true,
            isAuthorizedTeardown = true,
            isWithinOnboardingOrActivationGrace = false
        )

        assertEquals(AccessibilityDisableDecision.Allow, decision)
    }

    @Test
    fun allows_duringOnboardingOrActivationGrace() {
        val useCase = ShouldBlockAccessibilityDetailAccessUseCase(
            FakeStateProvider(UninstallProtectionSnapshot(isEnabled = true, isTimedLockExpired = false))
        )

        val decision = useCase(
            isFocusGuardAccessibilityEnabled = true,
            isFocusGuardServiceDetailScreen = true,
            isAuthorizedTeardown = false,
            isWithinOnboardingOrActivationGrace = true
        )

        assertEquals(AccessibilityDisableDecision.Allow, decision)
    }

    @Test
    fun debouncePreventsRepeatedFireInsideCooldownWindow() {
        assertTrue(AccessibilityDisablePolicy.isDetailBlockDue(0L, 5_000L))
        assertFalse(AccessibilityDisablePolicy.isDetailBlockDue(5_000L, 5_500L))
        assertFalse(AccessibilityDisablePolicy.isDetailBlockDue(5_000L, 6_999L))
        assertTrue(AccessibilityDisablePolicy.isDetailBlockDue(5_000L, 7_000L))
    }
}
