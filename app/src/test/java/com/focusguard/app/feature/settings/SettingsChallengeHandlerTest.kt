package com.focusguard.app.feature.settings

import com.focusguard.app.feature.settings.ui.SettingsChallengeHandler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsChallengeHandlerTest {

    @Test
    fun removingFrictionDescribesThatUninstallProtectionRemainsActive() {
        val challenge = SettingsChallengeHandler.createRemoveChallengeState(3)

        assertEquals("REMOVE_CHALLENGE", challenge.targetPayload)
        assertEquals("Accountability Challenge", challenge.targetName)
        assertTrue(challenge.description.contains("Friction challenge only"))
        assertTrue(challenge.description.contains("Uninstall Protection remains active with 3 days remaining"))
    }

    @Test
    fun removingFrictionWithoutATimedLockSaysAdminStateIsUnchanged() {
        val challenge = SettingsChallengeHandler.createRemoveChallengeState(0)

        assertTrue(challenge.description.contains("Uninstall Protection and Device Admin remain unchanged"))
    }

    @Test
    fun remainingDaysUsesSingularForOneDayAndPluralForMultipleDays() {
        val oneDay = SettingsChallengeHandler.createTurnOffProtectionChallenge(1)
        val twoDays = SettingsChallengeHandler.createTurnOffProtectionChallenge(2)
        val oneDayUninstall = SettingsChallengeHandler.createUninstallChallenge(1)

        assertTrue(oneDay.description.contains("1 day remaining"))
        assertTrue(twoDays.description.contains("2 days remaining"))
        assertTrue(oneDayUninstall.description.contains("1 day remaining"))
    }

    @Test
    fun pendingReopenStatesUseNeutralDescriptionsAndStableTargetIds() {
        val changeReopen = SettingsChallengeHandler.createPendingChangeChallengeState()
        val countdownReopen = SettingsChallengeHandler.createPendingLowerCountdownState()

        assertEquals("challenge_type", changeReopen.targetId)
        assertEquals("modify accountability challenge settings", changeReopen.description)
        assertEquals("countdown_seconds", countdownReopen.targetId)
        assertEquals("decrease block screen countdown", countdownReopen.description)
    }
}
