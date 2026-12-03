package com.focusguard.app.domain.policy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthGatePolicyTest {

    @Test
    fun signedOutAndOnboardingIncomplete_requiresLoginWithoutMessage() {
        val decision = AuthGatePolicy.resolve(
            AuthGateInput(
                isSignedIn = false,
                isUserRevokedOrDisabled = false,
                hasNetwork = true,
                isOnboardingComplete = false
            )
        )
        assertEquals(AuthGateDecision.Login(message = null), decision)
    }

    @Test
    fun existingGuestUserWithOnboardingComplete_requiresLoginWithoutMessage() {
        val decision = AuthGatePolicy.resolve(
            AuthGateInput(
                isSignedIn = false,
                isUserRevokedOrDisabled = false,
                hasNetwork = true,
                isOnboardingComplete = true
            )
        )
        assertEquals(AuthGateDecision.Login(message = null), decision)
    }

    @Test
    fun signedOutOffline_showsLoginWithoutExtraGateMessage() {
        for (onboardingComplete in listOf(false, true)) {
            val decision = AuthGatePolicy.resolve(
                AuthGateInput(
                    isSignedIn = false,
                    isUserRevokedOrDisabled = false,
                    hasNetwork = false,
                    isOnboardingComplete = onboardingComplete
                )
            )
            assertEquals(AuthGateDecision.Login(message = null), decision)
        }
    }

    @Test
    fun signedInCachedUserEntersMainEvenWithoutNetwork() {
        for (onboardingComplete in listOf(false, true)) {
            val decision = AuthGatePolicy.resolve(
                AuthGateInput(
                    isSignedIn = true,
                    isUserRevokedOrDisabled = false,
                    hasNetwork = false,
                    isOnboardingComplete = onboardingComplete
                )
            )
            assertEquals(AuthGateDecision.Main, decision)
        }
    }

    @Test
    fun signedInOnlineUserEntersMainRegardlessOfOnboardingFlag() {
        for (onboardingComplete in listOf(false, true)) {
            val decision = AuthGatePolicy.resolve(
                AuthGateInput(
                    isSignedIn = true,
                    isUserRevokedOrDisabled = false,
                    hasNetwork = true,
                    isOnboardingComplete = onboardingComplete
                )
            )
            assertEquals(AuthGateDecision.Main, decision)
        }
    }

    @Test
    fun revokedOrDisabledUserAlwaysRoutesToLoginWithMessage() {
        for (signedIn in listOf(false, true)) {
            for (hasNetwork in listOf(false, true)) {
                for (onboardingComplete in listOf(false, true)) {
                    val decision = AuthGatePolicy.resolve(
                        AuthGateInput(
                            isSignedIn = signedIn,
                            isUserRevokedOrDisabled = true,
                            hasNetwork = hasNetwork,
                            isOnboardingComplete = onboardingComplete
                        )
                    )
                    assertTrue(decision is AuthGateDecision.Login)
                    assertEquals(
                        AuthGateMessage.SESSION_REVOKED_OR_DISABLED,
                        (decision as AuthGateDecision.Login).message
                    )
                }
            }
        }
    }

    @Test
    fun exhaustiveTruthTable_matchesAll16States() {
        var mainCount = 0
        var loginNoMessageCount = 0
        var loginWithMessageCount = 0
        for (signedIn in listOf(false, true)) {
            for (revoked in listOf(false, true)) {
                for (hasNetwork in listOf(false, true)) {
                    for (onboardingComplete in listOf(false, true)) {
                        when (
                            val decision = AuthGatePolicy.resolve(
                                AuthGateInput(
                                    isSignedIn = signedIn,
                                    isUserRevokedOrDisabled = revoked,
                                    hasNetwork = hasNetwork,
                                    isOnboardingComplete = onboardingComplete
                                )
                            )
                        ) {
                            AuthGateDecision.Main -> mainCount++
                            is AuthGateDecision.Login -> if (decision.message == null) {
                                loginNoMessageCount++
                            } else {
                                loginWithMessageCount++
                            }
                        }
                    }
                }
            }
        }
        assertEquals(4, mainCount)
        assertEquals(4, loginNoMessageCount)
        assertEquals(8, loginWithMessageCount)
    }

    @Test
    fun cleanSignedOutDecisionHasNullMessage() {
        val decision = AuthGatePolicy.resolve(
            AuthGateInput(
                isSignedIn = false,
                isUserRevokedOrDisabled = false,
                hasNetwork = false,
                isOnboardingComplete = true
            )
        ) as AuthGateDecision.Login
        assertNull(decision.message)
    }
}
