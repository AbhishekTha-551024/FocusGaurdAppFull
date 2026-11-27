package com.focusguard.app.domain.policy

/**
 * Pure entry-gate policy deciding whether the pre-home Google Sign-In screen should be shown
 * once authentication state has been resolved.
 */
object LoginEntryPolicy {
    fun shouldShowLoginScreen(isSignedIn: Boolean, isOnboardingComplete: Boolean): Boolean =
        !isSignedIn && !isOnboardingComplete
}
