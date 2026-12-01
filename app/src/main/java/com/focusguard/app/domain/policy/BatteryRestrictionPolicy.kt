package com.focusguard.app.domain.policy

/**
 * Outcome of evaluating a click on a Battery optimization / background restriction option in Settings.
 */
sealed interface BatteryRestrictionDecision {
    data object Allow : BatteryRestrictionDecision
    data class Block(val reason: String) : BatteryRestrictionDecision
}

/**
 * Pure Kotlin decision table for guarding FocusGuard's battery restriction setting.
 * Zero android.* dependencies.
 *
 * Never blocks opening the battery page or choosing Unrestricted / Optimized.
 * Blocks ONLY clicking "Restricted" (or equivalent) for FocusGuard while protection or
 * Deep Focus is active and outside onboarding / authorized teardown grace windows.
 */
object BatteryRestrictionPolicy {

    const val REASON_BATTERY_RESTRICTION_PROTECTED =
        "Restricting FocusGuard background battery usage blocked while protection is active"

    fun evaluate(
        isUninstallProtectionEnabled: Boolean,
        isTimedLockExpired: Boolean,
        isDeepFocusSessionActive: Boolean,
        isAuthorizedTeardown: Boolean,
        isWithinOnboardingOrActivationGrace: Boolean,
        isFocusGuardBatteryScreen: Boolean,
        isRestrictActionClicked: Boolean
    ): BatteryRestrictionDecision {
        if (!isFocusGuardBatteryScreen || !isRestrictActionClicked) return BatteryRestrictionDecision.Allow
        if (isAuthorizedTeardown || isWithinOnboardingOrActivationGrace) return BatteryRestrictionDecision.Allow
        val isProtectionActive = isUninstallProtectionEnabled && !isTimedLockExpired
        if (!isProtectionActive && !isDeepFocusSessionActive) return BatteryRestrictionDecision.Allow
        return BatteryRestrictionDecision.Block(REASON_BATTERY_RESTRICTION_PROTECTED)
    }

    fun isBlockDue(lastBlockElapsedMs: Long, nowElapsedMs: Long, debounceMs: Long): Boolean {
        if (lastBlockElapsedMs <= 0L || nowElapsedMs < lastBlockElapsedMs) return true
        return nowElapsedMs - lastBlockElapsedMs >= debounceMs
    }
}
