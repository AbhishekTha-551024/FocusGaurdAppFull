package com.focusguard.app.domain.dial

/**
 * Pure Kotlin rate-limiter capping detent haptics/sound below 60 ticks/sec during fast flings.
 */
class FeedbackThrottle(
    private val minIntervalNanos: Long = DEFAULT_MIN_INTERVAL_NANOS
) {
    private var lastMinorEmitNanos: Long = Long.MIN_VALUE / 2
    private var lastMajorEmitNanos: Long = Long.MIN_VALUE / 2

    fun shouldEmitMinor(nowNanos: Long): Boolean {
        if (nowNanos - lastMinorEmitNanos < minIntervalNanos) return false
        lastMinorEmitNanos = nowNanos
        return true
    }

    fun shouldEmitMajor(nowNanos: Long): Boolean {
        val lastAnyEmitNanos = maxOf(lastMajorEmitNanos, lastMinorEmitNanos)
        if (lastAnyEmitNanos > Long.MIN_VALUE / 4 && nowNanos - lastAnyEmitNanos < MAJOR_FLOOR_NANOS) {
            return false
        }
        lastMajorEmitNanos = nowNanos
        lastMinorEmitNanos = nowNanos
        return true
    }

    fun reset() {
        lastMinorEmitNanos = Long.MIN_VALUE / 2
        lastMajorEmitNanos = Long.MIN_VALUE / 2
    }

    companion object {
        const val DEFAULT_MIN_INTERVAL_NANOS: Long = 16_666_667L // ~60 Hz cap
        const val MAJOR_FLOOR_NANOS: Long = 12_000_000L
    }
}
