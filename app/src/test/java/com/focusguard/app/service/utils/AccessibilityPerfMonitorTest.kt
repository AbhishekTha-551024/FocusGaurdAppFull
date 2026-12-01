package com.focusguard.app.service.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class AccessibilityPerfMonitorTest {
    @Test
    fun percentileUsesNearestRank() {
        val values = listOf(10L, 20L, 30L, 40L, 50L)

        assertEquals(30L, AccessibilityPerfMonitor.percentile(values, 50))
        assertEquals(50L, AccessibilityPerfMonitor.percentile(values, 95))
    }

    @Test
    fun percentileHandlesEmptySamples() {
        assertEquals(0L, AccessibilityPerfMonitor.percentile(emptyList(), 95))
    }
}
