package com.focusguard.app.overlay.manager

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayMountSessionTest {

    @Test
    fun `superseding session invalidates previous callbacks deterministically`() {
        val tracker = OverlaySessionTracker()

        val first = tracker.beginSession()
        assertTrue(tracker.isCurrent(first))

        val second = tracker.beginSession()
        assertFalse(tracker.isCurrent(first))
        assertTrue(tracker.isCurrent(second))

        // Ending the stale first session must NOT clear the active second session.
        assertFalse(tracker.endSession(first))
        assertTrue(tracker.isCurrent(second))

        // Only ending the active second session clears it.
        assertTrue(tracker.endSession(second))
        assertFalse(tracker.isCurrent(second))
    }

    @Test
    fun `clearAll invalidates active session so stale post actions are ignored`() {
        val tracker = OverlaySessionTracker()
        val id = tracker.beginSession()
        assertTrue(tracker.isCurrent(id))

        tracker.clearAll()
        assertFalse(tracker.isCurrent(id))
        assertFalse(tracker.endSession(id))
    }
}
