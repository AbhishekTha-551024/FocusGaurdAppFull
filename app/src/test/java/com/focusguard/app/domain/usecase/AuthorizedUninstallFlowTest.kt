package com.focusguard.app.domain.usecase

import com.focusguard.app.domain.policy.DeviceAdminDeactivationDecision
import com.focusguard.app.domain.policy.UninstallAttemptDecision
import com.focusguard.app.domain.policy.UninstallProtectionSnapshot
import com.focusguard.app.domain.repository.UninstallProtectionStateProvider
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class AuthorizedUninstallFlowTest {

    private class FakeStateProvider : UninstallProtectionStateProvider {
        var enabled: Boolean = true
        override fun currentUninstallProtectionState(): UninstallProtectionSnapshot =
            UninstallProtectionSnapshot(isEnabled = enabled, isTimedLockExpired = false)
    }

    @Test
    fun challengeSolvedForUninstall_disarmsProtection_deactivatesAdmin_thenLaunchesUninstall() = runTest {
        val stateProvider = FakeStateProvider()
        var isAdminActive = true
        val steps = mutableListOf<String>()

        AuthorizedUninstallFlow.execute(
            targetPayload = AuthorizedUninstallFlow.PAYLOAD_LAUNCH_UNINSTALL,
            disarmProtection = {
                stateProvider.enabled = false
                steps += "disarm"
            },
            deactivateDeviceAdmin = {
                isAdminActive = false
                steps += "deactivate_admin"
                true
            },
            launchCleanUninstall = {
                steps += "launch_uninstall"
            }
        )

        assertEquals(listOf("disarm", "deactivate_admin", "launch_uninstall"), steps)

        val adminDecision = ShouldBlockDeviceAdminDeactivationUseCase(stateProvider)(
            isDeviceAdminActive = isAdminActive,
            isWithinActivationGraceWindow = false,
            isAuthorizedTeardown = true,
            isFocusGuardDeviceAdminDetailScreen = true
        )
        assertEquals(DeviceAdminDeactivationDecision.Allow, adminDecision)

        val uninstallDecision = ShouldBlockUninstallAttemptUseCase(stateProvider)(
            isDeviceAdminActive = isAdminActive,
            isLauncherPopupForFocusGuard = true,
            isAppInfoOrUninstallScreen = true
        )
        assertEquals(UninstallAttemptDecision.Allow, uninstallDecision)
    }

    @Test
    fun challengeSolvedForDisableOnly_disarmsAndDeactivatesAdmin_withoutLaunchingUninstall() = runTest {
        val steps = mutableListOf<String>()

        AuthorizedUninstallFlow.execute(
            targetPayload = "false",
            disarmProtection = { steps += "disarm" },
            deactivateDeviceAdmin = {
                steps += "deactivate_admin"
                true
            },
            launchCleanUninstall = {
                steps += "launch_uninstall"
            }
        )

        assertEquals(listOf("disarm", "deactivate_admin"), steps)
    }
}
