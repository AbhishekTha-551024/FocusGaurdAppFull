package com.focusguard.app.domain.policy

fun interface MonotonicClock {
    fun elapsedRealtimeMs(): Long
}
