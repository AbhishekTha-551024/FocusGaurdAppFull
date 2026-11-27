package com.focusguard.app.service.handlers

import com.focusguard.app.core.common.constants.Timings

internal class LauncherAttemptPolicy {

    private enum class State {
        IDLE,
        ATTACHING,
        SHOWING
    }

    private var state = State.IDLE
    private var lastAcceptedEventTime = Long.MIN_VALUE
    private var attachingSinceElapsed = 0L
    private var currentGeneration = 0L

    @Synchronized
    fun begin(eventTime: Long, overlayShowing: Boolean): Long? {
        if (state == State.SHOWING && !overlayShowing) {
            state = State.IDLE
        }
        if (state == State.ATTACHING && !overlayShowing &&
            attachingSinceElapsed > 0L &&
            eventTime - attachingSinceElapsed >= Timings.LAUNCHER_ATTACHING_TIMEOUT_MS
        ) {
            state = State.IDLE
        }
        if (overlayShowing || state != State.IDLE || eventTime <= lastAcceptedEventTime) {
            return null
        }
        lastAcceptedEventTime = eventTime
        attachingSinceElapsed = eventTime
        state = State.ATTACHING
        currentGeneration++
        return currentGeneration
    }

    @Synchronized
    fun onOverlayAttached(generation: Long? = null) {
        if (generation != null && generation != currentGeneration) return
        if (state == State.ATTACHING) state = State.SHOWING
    }

    @Synchronized
    fun onOverlayDismissed() {
        if (state == State.SHOWING || state == State.ATTACHING) state = State.IDLE
        attachingSinceElapsed = 0L
        lastAcceptedEventTime = Long.MIN_VALUE
        currentGeneration++
    }

    @Synchronized
    fun resetOnIdle(overlayShowing: Boolean) {
        if (!overlayShowing && state != State.ATTACHING) {
            state = State.IDLE
            attachingSinceElapsed = 0L
            lastAcceptedEventTime = Long.MIN_VALUE
        }
    }

    @Synchronized
    fun isAttaching(): Boolean = state == State.ATTACHING

    @Synchronized
    fun shouldRetry(overlayShowing: Boolean, generation: Long? = null): Boolean =
        state == State.ATTACHING && !overlayShowing && (generation == null || generation == currentGeneration)

    @Synchronized
    fun onAttachFailed(generation: Long? = null) {
        if (generation != null && generation != currentGeneration) return
        if (state == State.ATTACHING) {
            state = State.IDLE
            attachingSinceElapsed = 0L
        }
    }
}
