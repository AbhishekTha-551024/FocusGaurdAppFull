package com.focusguard.app.domain.policy

import com.focusguard.app.domain.repository.UninstallProtectionStateProvider
import com.focusguard.app.domain.usecase.ShouldBlockDeviceAdminDeactivationUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceAdminDeactivationPolicyTest {

    private class FakeStateProvider(
        private var snapshot: UninstallProtectionSnapshot
    ) : UninstallProtectionStateProvider {
        override fun currentUninstallProtectionState(): UninstallProtectionSnapshot = snapshot
    }

    @Test
    fun blocks_whenProtectionOnAndFocusGuardAdminDetailScreenIsOpen() {
        val useCase = ShouldBlockDeviceAdminDeactivationUseCase(
            FakeStateProvider(UninstallProtectionSnapshot(isEnabled = true, isTimedLockExpired = false))
        )

        val result = useCase(
            isDeviceAdminActive = true,
            isWithinActivationGraceWindow = false,
            isAuthorizedTeardown = false,
            isFocusGuardDeviceAdminDetailScreen = true
        )

        assertTrue(result is DeviceAdminDeactivationDecision.Block)
    }

    @Test
    fun allows_whenUninstallProtectionIsOff() {
        val useCase = ShouldBlockDeviceAdminDeactivationUseCase(
            FakeStateProvider(UninstallProtectionSnapshot(isEnabled = false, isTimedLockExpired = false))
        )

        val result = useCase(
            isDeviceAdminActive = true,
            isWithinActivationGraceWindow = false,
            isAuthorizedTeardown = false,
            isFocusGuardDeviceAdminDetailScreen = true
        )

        assertEquals(DeviceAdminDeactivationDecision.Allow, result)
    }

    @Test
    fun allows_whenTimedLockExpired() {
        val useCase = ShouldBlockDeviceAdminDeactivationUseCase(
            FakeStateProvider(UninstallProtectionSnapshot(isEnabled = true, isTimedLockExpired = true))
        )

        val result = useCase(
            isDeviceAdminActive = true,
            isWithinActivationGraceWindow = false,
            isAuthorizedTeardown = false,
            isFocusGuardDeviceAdminDetailScreen = true
        )

        assertEquals(DeviceAdminDeactivationDecision.Allow, result)
    }

    @Test
    fun allows_whenAuthorizedTeardownIsActive() {
        val useCase = ShouldBlockDeviceAdminDeactivationUseCase(
            FakeStateProvider(UninstallProtectionSnapshot(isEnabled = true, isTimedLockExpired = false))
        )

        val result = useCase(
            isDeviceAdminActive = true,
            isWithinActivationGraceWindow = false,
            isAuthorizedTeardown = true,
            isFocusGuardDeviceAdminDetailScreen = true
        )

        assertEquals(DeviceAdminDeactivationDecision.Allow, result)
    }

    @Test
    fun allows_withinActivationGraceWindowBeforeAdminActivated() {
        val decision = DeviceAdminDeactivationPolicy.evaluate(
            isUninstallProtectionEnabled = true,
            isTimedLockExpired = false,
            isDeviceAdminActive = false,
            isWithinActivationGraceWindow = true,
            isAuthorizedTeardown = false,
            isFocusGuardDeviceAdminDetailScreen = true
        )

        assertEquals(DeviceAdminDeactivationDecision.Allow, decision)
    }

    @Test
    fun allows_whenScreenIsNotFocusGuardAdminDetailScreen() {
        val useCase = ShouldBlockDeviceAdminDeactivationUseCase(
            FakeStateProvider(UninstallProtectionSnapshot(isEnabled = true, isTimedLockExpired = false))
        )

        val result = useCase(
            isDeviceAdminActive = true,
            isWithinActivationGraceWindow = false,
            isAuthorizedTeardown = false,
            isFocusGuardDeviceAdminDetailScreen = false
        )

        assertEquals(DeviceAdminDeactivationDecision.Allow, result)
    }
}
