package com.focusguard.app.domain.policy

/**
 * Outcome of evaluating whether an active FocusGuard Device Admin detail screen should be blocked.
 */
sealed interface DeviceAdminDeactivationDecision {
    data object Allow : DeviceAdminDeactivationDecision
    data class Block(val reason: String) : DeviceAdminDeactivationDecision
}

/**
 * Pure Kotlin decision table for FocusGuard Device Admin deactivation attempts.
 * Zero android.* dependencies.
 */
object DeviceAdminDeactivationPolicy {

    const val REASON_DEVICE_ADMIN_PROTECTED = "FocusGuard Device Admin deactivation screen blocked"

    fun evaluate(
        isUninstallProtectionEnabled: Boolean,
        isTimedLockExpired: Boolean,
        isDeviceAdminActive: Boolean,
        isWithinActivationGraceWindow: Boolean,
        isAuthorizedTeardown: Boolean,
        isFocusGuardDeviceAdminDetailScreen: Boolean
    ): DeviceAdminDeactivationDecision {
        if (!isFocusGuardDeviceAdminDetailScreen) return DeviceAdminDeactivationDecision.Allow
        if (isAuthorizedTeardown) return DeviceAdminDeactivationDecision.Allow
        if (isWithinActivationGraceWindow && !isDeviceAdminActive) return DeviceAdminDeactivationDecision.Allow
        if (!isUninstallProtectionEnabled || isTimedLockExpired) return DeviceAdminDeactivationDecision.Allow
        if (!isDeviceAdminActive) return DeviceAdminDeactivationDecision.Allow
        return DeviceAdminDeactivationDecision.Block(REASON_DEVICE_ADMIN_PROTECTED)
    }
}
