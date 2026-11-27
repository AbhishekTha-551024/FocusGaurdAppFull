package com.focusguard.app.domain.policy

import com.focusguard.app.domain.repository.UninstallProtectionStateProvider
import com.focusguard.app.domain.usecase.ShouldBlockUninstallAttemptUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UninstallAttemptPolicyTest {

    @Test
    fun `blocks launcher popup when protection is ON and admin is active and not expired`() {
        val decision = UninstallAttemptPolicy.evaluate(
            isUninstallProtectionEnabled = true,
            isDeviceAdminActive = true,
            isTimedLockExpired = false,
            isLauncherPopupForFocusGuard = true
        )
        assertEquals(UninstallAttemptDecision.Block(UninstallBlockReason.LAUNCHER_POPUP), decision)
    }

    @Test
    fun `allows launcher popup when popup belongs to another app`() {
        val decision = UninstallAttemptPolicy.evaluate(
            isUninstallProtectionEnabled = true,
            isDeviceAdminActive = true,
            isTimedLockExpired = false,
            isLauncherPopupForFocusGuard = false,
            isAppInfoOrUninstallScreen = false
        )
        assertEquals(UninstallAttemptDecision.Allow, decision)
    }

    @Test
    fun `allows all targets when protection is OFF`() {
        val launcherDecision = UninstallAttemptPolicy.evaluate(
            isUninstallProtectionEnabled = false,
            isDeviceAdminActive = true,
            isTimedLockExpired = false,
            isLauncherPopupForFocusGuard = true,
            isAppInfoOrUninstallScreen = true
        )
        assertEquals(UninstallAttemptDecision.Allow, launcherDecision)
    }

    @Test
    fun `allows all targets when timed lock is expired`() {
        val decision = UninstallAttemptPolicy.evaluate(
            isUninstallProtectionEnabled = true,
            isDeviceAdminActive = true,
            isTimedLockExpired = true,
            isLauncherPopupForFocusGuard = true,
            isAppInfoOrUninstallScreen = true
        )
        assertEquals(UninstallAttemptDecision.Allow, decision)
    }

    @Test
    fun `allows all targets when device admin is inactive`() {
        val decision = UninstallAttemptPolicy.evaluate(
            isUninstallProtectionEnabled = true,
            isDeviceAdminActive = false,
            isTimedLockExpired = false,
            isLauncherPopupForFocusGuard = true,
            isAppInfoOrUninstallScreen = true
        )
        assertEquals(UninstallAttemptDecision.Allow, decision)
    }

    @Test
    fun `blocks App Info or uninstall dialog when protection is active`() {
        val decision = UninstallAttemptPolicy.evaluate(
            isUninstallProtectionEnabled = true,
            isDeviceAdminActive = true,
            isTimedLockExpired = false,
            isLauncherPopupForFocusGuard = false,
            isAppInfoOrUninstallScreen = true
        )
        assertEquals(
            UninstallAttemptDecision.Block(UninstallBlockReason.SETTINGS_APP_INFO_OR_UNINSTALL),
            decision
        )
    }

    @Test
    fun `use case delegates to snapshot from UninstallProtectionStateProvider`() {
        val activeUseCase = ShouldBlockUninstallAttemptUseCase(
            stateProvider = object : UninstallProtectionStateProvider {
                override fun currentUninstallProtectionState() =
                    UninstallProtectionSnapshot(isEnabled = true, isTimedLockExpired = false)
            }
        )
        assertTrue(
            activeUseCase(
                isDeviceAdminActive = true,
                isLauncherPopupForFocusGuard = true
            ) is UninstallAttemptDecision.Block
        )

        val expiredUseCase = ShouldBlockUninstallAttemptUseCase(
            stateProvider = object : UninstallProtectionStateProvider {
                override fun currentUninstallProtectionState() =
                    UninstallProtectionSnapshot(isEnabled = true, isTimedLockExpired = true)
            }
        )
        assertEquals(
            UninstallAttemptDecision.Allow,
            expiredUseCase(isDeviceAdminActive = true, isLauncherPopupForFocusGuard = true)
        )
    }
}
