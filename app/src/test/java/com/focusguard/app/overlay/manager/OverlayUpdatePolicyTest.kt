package com.focusguard.app.overlay.manager

import com.focusguard.app.domain.model.*
import org.junit.Assert.assertEquals
import org.junit.Test

class OverlayUpdatePolicyTest {

    private val chrome = TriggerAppInfo("com.android.chrome", "Chrome")
    private val fb = TriggerAppInfo("com.facebook.katana", "Facebook")

    @Test
    fun notShowing_alwaysMountsNewOverlay() {
        val reason = BlockReason.ReelsOrShortsBlocked(fb, ShortVideoPlatform.FACEBOOK_REELS, ShortVideoSurface.REELS_TAB)
        assertEquals(
            OverlayUpdateAction.MOUNT_NEW,
            OverlayUpdatePolicy.decide(isShowing = false, currentReason = null, incomingReason = reason)
        )
        assertEquals(
            OverlayUpdateAction.MOUNT_NEW,
            OverlayUpdatePolicy.decide(isShowing = false, currentReason = reason, incomingReason = reason)
        )
    }

    @Test
    fun sameReasonWhileShowing_ignoresRepeatWithoutFlicker() {
        val reasonA = BlockReason.HardBlockedApp(chrome)
        val reasonACopy = BlockReason.HardBlockedApp(chrome)
        assertEquals(
            OverlayUpdateAction.IGNORE_SAME_REASON,
            OverlayUpdatePolicy.decide(isShowing = true, currentReason = reasonA, incomingReason = reasonACopy)
        )
    }

    @Test
    fun differentReasonWhileShowing_updatesContentInPlace() {
        val initial = BlockReason.ReelsOrShortsBlocked(fb, ShortVideoPlatform.FACEBOOK_REELS, ShortVideoSurface.REELS_TAB)
        val escalated = BlockReason.TimeLimitReached(fb, limitMinutes = 30, usedMinutes = 30, resetsAtEpochMs = 0L)
        assertEquals(
            OverlayUpdateAction.UPDATE_IN_PLACE,
            OverlayUpdatePolicy.decide(isShowing = true, currentReason = initial, incomingReason = escalated)
        )
    }
}
