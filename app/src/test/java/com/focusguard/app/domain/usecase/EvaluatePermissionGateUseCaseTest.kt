package com.focusguard.app.domain.usecase

import com.focusguard.app.domain.model.FocusFeature
import com.focusguard.app.domain.model.GuardCapability
import com.focusguard.app.domain.model.PermissionGateResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EvaluatePermissionGateUseCaseTest {

    private val useCase = EvaluatePermissionGateUseCase()

    @Test
    fun `returns Granted when all required capabilities for feature are active`() {
        val result = useCase(
            feature = FocusFeature.REELS_BLOCKING,
            grantedCapabilities = mapOf(
                GuardCapability.ACCESSIBILITY to true,
                GuardCapability.OVERLAY to true,
                GuardCapability.USAGE_ACCESS to false // Not needed for Reels!
            )
        )
        assertEquals(PermissionGateResult.Granted, result)
    }

    @Test
    fun `time limits requires Usage Access in addition to Accessibility and Overlay`() {
        val result = useCase(
            feature = FocusFeature.TIME_LIMITS,
            grantedCapabilities = mapOf(
                GuardCapability.ACCESSIBILITY to true,
                GuardCapability.OVERLAY to true,
                GuardCapability.USAGE_ACCESS to false
            )
        )
        assertEquals(
            PermissionGateResult.NeedsRationale(listOf(GuardCapability.USAGE_ACCESS)),
            result
        )
    }

    @Test
    fun `after rationale acknowledged returns NeedsSettings with Android 13 restricted hint for sideloaded Accessibility`() {
        val result = useCase(
            feature = FocusFeature.APP_BLOCKING,
            grantedCapabilities = mapOf(
                GuardCapability.ACCESSIBILITY to false,
                GuardCapability.OVERLAY to true
            ),
            acknowledgedRationales = setOf(GuardCapability.ACCESSIBILITY),
            sdkInt = 34,
            isSideloadedRestricted = true
        )
        assertTrue(result is PermissionGateResult.NeedsSettings)
        val settings = result as PermissionGateResult.NeedsSettings
        assertEquals(listOf(GuardCapability.ACCESSIBILITY), settings.missing)
        assertTrue(settings.showRestrictedSettingsHint)
    }

    @Test
    fun `notifications capability is auto-granted below Android 13`() {
        val result = useCase(
            feature = FocusFeature.NOTIFICATIONS_ALERTS,
            grantedCapabilities = mapOf(GuardCapability.NOTIFICATIONS to false),
            sdkInt = 32
        )
        assertEquals(PermissionGateResult.Granted, result)
    }

    @Test
    fun `revoked permission later re-gates and BlockedByOs handles restricted Device Admin`() {
        val revoked = useCase(
            feature = FocusFeature.TIME_LIMITS,
            grantedCapabilities = mapOf(
                GuardCapability.ACCESSIBILITY to true,
                GuardCapability.USAGE_ACCESS to false
            )
        )
        assertFalse(revoked is PermissionGateResult.Granted)

        val noOverlayNeeded = useCase(
            feature = FocusFeature.UNSUPPORTED_BROWSERS,
            grantedCapabilities = mapOf(
                GuardCapability.ACCESSIBILITY to true,
                GuardCapability.OVERLAY to false
            )
        )
        assertEquals(PermissionGateResult.Granted, noOverlayNeeded)

        val blocked = useCase(
            feature = FocusFeature.UNINSTALL_PROTECTION,
            grantedCapabilities = mapOf(
                GuardCapability.ACCESSIBILITY to true,
                GuardCapability.DEVICE_ADMIN to false
            ),
            deviceAdminSupported = false
        )
        assertTrue(blocked is PermissionGateResult.BlockedByOs)
    }

    @Test
    fun `adult content feature requires Accessibility and Overlay without any VPN capability`() {
        val rationale = useCase(
            feature = FocusFeature.ADULT_CONTENT,
            grantedCapabilities = mapOf(
                GuardCapability.ACCESSIBILITY to false,
                GuardCapability.OVERLAY to true
            )
        )
        assertEquals(PermissionGateResult.NeedsRationale(listOf(GuardCapability.ACCESSIBILITY)), rationale)

        val granted = useCase(
            feature = FocusFeature.ADULT_CONTENT,
            grantedCapabilities = mapOf(
                GuardCapability.ACCESSIBILITY to true,
                GuardCapability.OVERLAY to true
            )
        )
        assertEquals(PermissionGateResult.Granted, granted)
    }
}
