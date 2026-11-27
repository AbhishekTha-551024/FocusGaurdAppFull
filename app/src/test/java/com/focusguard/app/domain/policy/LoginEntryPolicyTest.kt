package com.focusguard.app.domain.policy

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LoginEntryPolicyTest {

    @Test
    fun shouldShowLoginScreen_returnsTrue_whenSignedOutAndOnboardingIncomplete() {
        assertTrue(LoginEntryPolicy.shouldShowLoginScreen(isSignedIn = false, isOnboardingComplete = false))
    }

    @Test
    fun shouldShowLoginScreen_returnsFalse_whenUserContinuedWithoutLogin() {
        assertFalse(LoginEntryPolicy.shouldShowLoginScreen(isSignedIn = false, isOnboardingComplete = true))
    }

    @Test
    fun shouldShowLoginScreen_returnsFalse_whenSignedIn() {
        assertFalse(LoginEntryPolicy.shouldShowLoginScreen(isSignedIn = true, isOnboardingComplete = false))
        assertFalse(LoginEntryPolicy.shouldShowLoginScreen(isSignedIn = true, isOnboardingComplete = true))
    }
}
