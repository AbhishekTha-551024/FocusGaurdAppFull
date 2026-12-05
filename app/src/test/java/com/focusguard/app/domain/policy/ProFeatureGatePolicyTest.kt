package com.focusguard.app.domain.policy

import com.focusguard.app.core.model.ChallengeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProFeatureGatePolicyTest {

    @Test
    fun `one-day uninstall protection is free`() {
        assertFalse(ProFeatureGatePolicy.requiresProForUninstallDays(isPro = false, days = 1))
    }

    @Test
    fun `multi-day uninstall protection requires Pro`() {
        assertTrue(ProFeatureGatePolicy.requiresProForUninstallDays(isPro = false, days = 2))
        assertTrue(ProFeatureGatePolicy.requiresProForUninstallDays(isPro = false, days = 30))
        assertFalse(ProFeatureGatePolicy.requiresProForUninstallDays(isPro = true, days = 30))
    }

    @Test
    fun `the 24-hour wait challenge is free and is the free default`() {
        assertEquals(ChallengeType.DELAY, ProFeatureGatePolicy.FREE_CHALLENGE_TYPE)
        assertFalse(ProFeatureGatePolicy.requiresProForChallenge(false, ChallengeType.DELAY, ChallengeType.TYPING))
    }

    @Test
    fun `switching to Typing Pledge or Accountability Partner requires Pro`() {
        assertTrue(ProFeatureGatePolicy.requiresProForChallenge(false, ChallengeType.TYPING, ChallengeType.DELAY))
        assertTrue(ProFeatureGatePolicy.requiresProForChallenge(false, ChallengeType.PARTNER, ChallengeType.DELAY))
    }

    @Test
    fun `Pro users can pick any challenge`() {
        ChallengeType.entries.forEach { type ->
            assertFalse(ProFeatureGatePolicy.requiresProForChallenge(true, type, ChallengeType.DELAY))
        }
    }

    @Test
    fun `grandfathered users keep the Pro challenge they already have after downgrading`() {
        assertFalse(ProFeatureGatePolicy.requiresProForChallenge(false, ChallengeType.TYPING, ChallengeType.TYPING))
        assertFalse(ProFeatureGatePolicy.requiresProForChallenge(false, ChallengeType.PARTNER, ChallengeType.PARTNER))
    }

    @Test
    fun `only the documented Pro challenge types are gated`() {
        assertTrue(ProFeatureGatePolicy.isChallengeTypePro(ChallengeType.TYPING))
        assertTrue(ProFeatureGatePolicy.isChallengeTypePro(ChallengeType.PARTNER))
        assertFalse(ProFeatureGatePolicy.isChallengeTypePro(ChallengeType.DELAY))
    }
}
