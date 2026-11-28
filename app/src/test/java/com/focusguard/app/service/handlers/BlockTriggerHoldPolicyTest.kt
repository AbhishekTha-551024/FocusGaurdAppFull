package com.focusguard.app.service.handlers

import com.focusguard.app.domain.model.*
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockTriggerHoldPolicyTest {

    private val sampleApp = TriggerAppInfo("com.example.app", "Example")

    @Test
    fun hardAppBlocksDoNotReleaseBeforeCountdownWhenRedirectingHome() {
        val hardReasons: List<BlockReason> = listOf(
            BlockReason.HardBlockedApp(sampleApp),
            BlockReason.TimeLimitReached(sampleApp, 30, 30, 0L),
            BlockReason.ScheduleBlock(sampleApp, "Work", 17, 0),
            BlockReason.AntiCloner(sampleApp, ClonerDetectionSource.CLONER_PACKAGE),
            BlockReason.NewAppInstallBlock(sampleApp),
            BlockReason.MindfulAllowanceEnded(sampleApp, 5)
        )

        hardReasons.forEach { reason ->
            assertFalse(BlockTrigger.shouldHoldWhileForeground(reason, exitsToHome = true))
            assertTrue(BlockTrigger.shouldHoldWhileForeground(reason, exitsToHome = false))
        }
    }

    @Test
    fun transientContentAndTamperBlocksStillAutoDismiss() {
        val transientReasons: List<BlockReason> = listOf(
            BlockReason.KeywordDetected(MatchSurface.SEARCH_FIELD, sampleApp, KeywordMatchSource.USER_KEYWORD, "gaming"),
            BlockReason.AdultSite(MatchSurface.URL_BAR, sampleApp, AdultSiteCategory.ADULT_DOMAIN, "blocked.invalid"),
            BlockReason.ReelsOrShortsBlocked(sampleApp, ShortVideoPlatform.INSTAGRAM_REELS, ShortVideoSurface.REELS_TAB),
            BlockReason.IncognitoBlocked(sampleApp),
            BlockReason.UninstallProtection.LauncherLongPressPopup(sampleApp),
            BlockReason.SettingsTamper.HideAppsBlocked(sampleApp, inSystemSettings = true)
        )

        transientReasons.forEach { reason ->
            assertFalse(BlockTrigger.shouldHoldWhileForeground(reason, exitsToHome = false))
        }
    }

    @Test
    fun sessionLockHoldsWhileBlockedAppStaysForegroundAndSkipsBackHome() {
        val deepFocus = BlockReason.DeepFocusOrLockdown(sampleApp, 60_000L)
        assertFalse(BlockTrigger.shouldStepBackBeforeOverlaySurface(deepFocus))
        assertFalse(BlockTrigger.shouldExitToHomeAfterAttach(deepFocus))
        assertTrue(BlockTrigger.shouldHoldWhileForeground(deepFocus, exitsToHome = false))
    }

    @Test
    fun allNonSessionBlocksStepBackThenExitHomeAfterOverlayAttach() {
        val exitReasons: List<BlockReason> = listOf(
            BlockReason.HardBlockedApp(sampleApp),
            BlockReason.TimeLimitReached(sampleApp, 30, 30, 0L),
            BlockReason.ScheduleBlock(sampleApp, "Focus", 18, 0),
            BlockReason.ReelsOrShortsBlocked(sampleApp, ShortVideoPlatform.YOUTUBE_SHORTS, ShortVideoSurface.SHORTS_TAB),
            BlockReason.KeywordDetected(MatchSurface.URL_BAR, sampleApp, KeywordMatchSource.USER_KEYWORD, "test"),
            BlockReason.IncognitoBlocked(sampleApp),
            BlockReason.UninstallProtection.UninstallDialog(sampleApp, isPlayStore = false),
            BlockReason.DeviceAdminDeactivation(sampleApp, deactivateClicked = false),
            BlockReason.AntiCloner(sampleApp, ClonerDetectionSource.CLONER_PACKAGE)
        )

        exitReasons.forEach { reason ->
            assertTrue(BlockTrigger.shouldStepBackBeforeOverlaySurface(reason))
            assertTrue(BlockTrigger.shouldExitToHomeAfterAttach(reason))
        }
    }
}
