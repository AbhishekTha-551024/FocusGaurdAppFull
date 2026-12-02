package com.focusguard.app.core.model

/**
 * Provides an optional build-variant override (in ms) for Delay challenge wait duration.
 * Release builds bind `null`; debug builds bind a 2-minute test override in `src/debug`.
 */
interface DelayDurationOverride {
    fun overrideDelayMs(): Long?
}
