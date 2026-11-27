package com.focusguard.app.service.handlers

import com.focusguard.app.core.common.constants.Timings
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherAttemptPolicyTest {

    @Test
    fun `coalesces duplicate events while overlay is attaching`() {
        val policy = LauncherAttemptPolicy()

        assertNotNull(policy.begin(eventTime = 100L, overlayShowing = false))
        assertNull(policy.begin(eventTime = 101L, overlayShowing = false))
    }

    @Test
    fun `allows a new attempt immediately after overlay dismissal`() {
        val policy = LauncherAttemptPolicy()

        val gen = policy.begin(eventTime = 100L, overlayShowing = false)
        assertNotNull(gen)
        policy.onOverlayAttached(gen)
        policy.onOverlayDismissed()

        assertFalse(policy.shouldRetry(overlayShowing = false, generation = gen))
        assertNotNull(policy.begin(eventTime = 101L, overlayShowing = false))
    }

    @Test
    fun `allows a new attempt after overlay attachment failure`() {
        val policy = LauncherAttemptPolicy()

        val gen = policy.begin(eventTime = 100L, overlayShowing = false)
        assertNotNull(gen)
        assertTrue(policy.shouldRetry(overlayShowing = false, generation = gen))
        policy.onAttachFailed(gen)

        assertNotNull(policy.begin(eventTime = 101L, overlayShowing = false))
    }

    @Test
    fun `does not attempt while another overlay is already showing`() {
        val policy = LauncherAttemptPolicy()

        assertNull(policy.begin(eventTime = 100L, overlayShowing = true))
        assertNotNull(policy.begin(eventTime = 100L, overlayShowing = false))
    }

    @Test
    fun `allows a back-to-back attempt immediately after dismiss even with same timestamp`() {
        val policy = LauncherAttemptPolicy()

        val gen = policy.begin(eventTime = 500L, overlayShowing = false)
        assertNotNull(gen)
        policy.onOverlayAttached(gen)
        policy.onOverlayDismissed()

        assertNotNull(policy.begin(eventTime = 500L, overlayShowing = false))
    }

    @Test
    fun `resetOnIdle clears stale state so next attempt is not skipped`() {
        val policy = LauncherAttemptPolicy()

        val gen = policy.begin(eventTime = 500L, overlayShowing = false)
        assertNotNull(gen)
        policy.onOverlayAttached(gen)
        policy.resetOnIdle(overlayShowing = false)

        assertNotNull(policy.begin(eventTime = 500L, overlayShowing = false))
    }

    @Test
    fun `does not accept duplicate or older event timestamps`() {
        val policy = LauncherAttemptPolicy()

        val gen = policy.begin(eventTime = 100L, overlayShowing = false)
        assertNotNull(gen)
        policy.onAttachFailed(gen)

        assertNull(policy.begin(eventTime = 100L, overlayShowing = false))
        assertNull(policy.begin(eventTime = 99L, overlayShowing = false))
    }

    @Test
    fun `stale attaching state expires after timeout and rejects old generation callbacks`() {
        val policy = LauncherAttemptPolicy()

        val firstGen = policy.begin(eventTime = 1_000L, overlayShowing = false)
        assertNotNull(firstGen)
        assertNull(policy.begin(eventTime = 1_000L + Timings.LAUNCHER_ATTACHING_TIMEOUT_MS - 1L, overlayShowing = false))

        val secondGen = policy.begin(eventTime = 1_000L + Timings.LAUNCHER_ATTACHING_TIMEOUT_MS, overlayShowing = false)
        assertNotNull(secondGen)
        assertNotEquals(firstGen, secondGen)

        assertFalse(policy.shouldRetry(overlayShowing = false, generation = firstGen))
        assertTrue(policy.shouldRetry(overlayShowing = false, generation = secondGen))
        policy.onAttachFailed(firstGen)
        assertTrue(policy.shouldRetry(overlayShowing = false, generation = secondGen))
    }
}
