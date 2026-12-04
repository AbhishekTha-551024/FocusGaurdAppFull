package com.focusguard.app.domain.policy

/**
 * Decision returned before letting the user interact with FocusGuard's Accessibility Service
 * detail screen in Settings.
 */
sealed interface AccessibilityDisableDecision {
    data object Allow : AccessibilityDisableDecision
    data class Block(val reason: String) : AccessibilityDisableDecision
}

/**
 * Pure Kotlin policy deciding whether opening FocusGuard's Accessibility Service detail page
 * should be blocked early (before reaching the toggle switch). Zero android.* dependencies.
 */
object AccessibilityDisablePolicy {

    const val REASON_ACCESSIBILITY_PROTECTED = "FocusGuard Accessibility detail screen blocked"
    const val DETAIL_BLOCK_DEBOUNCE_MS = 2_000L

    fun evaluate(
        isProtectionEnabled: Boolean,
        isTimedLockExpired: Boolean,
        isFocusGuardAccessibilityEnabled: Boolean,
        isFocusGuardServiceDetailScreen: Boolean,
        isAuthorizedTeardown: Boolean,
        isWithinOnboardingOrActivationGrace: Boolean,
        isWithinEnableSettleWindow: Boolean = false
    ): AccessibilityDisableDecision {
        // User must ALWAYS be able to open the detail screen when Accessibility is OFF (setup/re-enable).
        if (!isFocusGuardAccessibilityEnabled) return AccessibilityDisableDecision.Allow
        if (!isFocusGuardServiceDetailScreen) return AccessibilityDisableDecision.Allow
        if (isAuthorizedTeardown) return AccessibilityDisableDecision.Allow
        if (isWithinOnboardingOrActivationGrace) return AccessibilityDisableDecision.Allow
        if (isWithinEnableSettleWindow) return AccessibilityDisableDecision.Allow
        if (!isProtectionEnabled || isTimedLockExpired) return AccessibilityDisableDecision.Allow
        return AccessibilityDisableDecision.Block(REASON_ACCESSIBILITY_PROTECTED)
    }

    /** True only on a fresh OFF->ON connect over Settings/blank foreground (never on OEM restart). */
    fun shouldArmPostEnableSettle(
        isSettingsOrBlankForeground: Boolean,
        isUnexpectedRestart: Boolean
    ): Boolean = !isUnexpectedRestart && isSettingsOrBlankForeground

    /**
     * Clears the post-enable settle window once navigation leaves Settings cleanly (ignoring
     * SystemUI/Android transient overlays while the confirmation dialog dismisses).
     */
    fun shouldClearPostEnableSettleOnPackage(
        packageName: String,
        isSettingsOrA11yPackage: Boolean
    ): Boolean {
        if (isSettingsOrA11yPackage) return false
        val lower = packageName.trim().lowercase()
        return lower.isNotEmpty() && lower != "com.android.systemui" && lower != "android"
    }

    /** Prevents rapid duplicate interceptions while Settings transitions back to Home. */
    fun isDetailBlockDue(
        lastBlockedElapsedMs: Long,
        nowElapsedMs: Long,
        debounceMs: Long = DETAIL_BLOCK_DEBOUNCE_MS
    ): Boolean {
        if (lastBlockedElapsedMs <= 0L) return true
        if (nowElapsedMs < lastBlockedElapsedMs) return true
        return nowElapsedMs - lastBlockedElapsedMs >= debounceMs
    }
}
