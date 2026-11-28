package com.focusguard.app.domain.usecase

import com.focusguard.app.domain.model.FocusFeature
import com.focusguard.app.domain.model.GuardCapability
import com.focusguard.app.domain.model.PermissionGateResult
import com.focusguard.app.domain.model.RequiredCapabilitiesForFeature
import javax.inject.Inject

/**
 * Pure Kotlin use case evaluating whether a [FocusFeature] has all required capabilities
 * or needs an inline rationale/disclosure, Settings deep-link, or OS-level restriction note.
 */
class EvaluatePermissionGateUseCase @Inject constructor() {

    operator fun invoke(
        feature: FocusFeature,
        grantedCapabilities: Map<GuardCapability, Boolean>,
        acknowledgedRationales: Set<GuardCapability> = emptySet(),
        sdkInt: Int = 34,
        isSideloadedRestricted: Boolean = false,
        deviceAdminSupported: Boolean = true,
        notificationsBlockedByPolicy: Boolean = false
    ): PermissionGateResult {
        val required = RequiredCapabilitiesForFeature.forFeature(feature)
        val missing = required.filter { cap ->
            if (cap == GuardCapability.NOTIFICATIONS && sdkInt < 33) {
                false
            } else {
                grantedCapabilities[cap] != true
            }
        }
        if (missing.isEmpty()) return PermissionGateResult.Granted

        if (GuardCapability.DEVICE_ADMIN in missing && !deviceAdminSupported) {
            return PermissionGateResult.BlockedByOs(
                "Device Administrator is restricted by this device or work profile policy."
            )
        }
        if (missing.size == 1 && missing.first() == GuardCapability.NOTIFICATIONS && notificationsBlockedByPolicy) {
            return PermissionGateResult.BlockedByOs(
                "Notifications are blocked by system policy. Enable them in System Settings if needed."
            )
        }

        val needsRationale = missing.any { it !in acknowledgedRationales }
        if (needsRationale) {
            return PermissionGateResult.NeedsRationale(missing)
        }

        val showRestrictedHint = sdkInt >= 33 &&
            isSideloadedRestricted &&
            GuardCapability.ACCESSIBILITY in missing
        return PermissionGateResult.NeedsSettings(
            missing = missing,
            showRestrictedSettingsHint = showRestrictedHint
        )
    }
}
