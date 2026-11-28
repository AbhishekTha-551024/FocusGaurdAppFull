package com.focusguard.app.core.designsystem.feedback

import android.view.View
import androidx.compose.runtime.staticCompositionLocalOf
import com.focusguard.app.core.datastore.DesignPreferences
import com.focusguard.app.domain.dial.FeedbackThrottle
import javax.inject.Inject
import javax.inject.Singleton

enum class TactileCue {
    MINOR_TICK,
    MAJOR_TICK,
    PRESET_SNAP,
    BOUNDARY_BUMP,
    LOCK_CONFIRM,
    TOGGLE_ON,
    TOGGLE_OFF
}

interface HapticsEngine {
    fun perform(cue: TactileCue, view: View? = null)
}

interface SoundEngine {
    fun preload()
    fun play(cue: TactileCue)
    fun release()
}

/**
 * Single coordinated feedback facade gating haptics and subtle UI sounds behind
 * user settings and a 60 Hz burst rate-limiter.
 */
@Singleton
class FocusFeedbackController @Inject constructor(
    private val haptics: HapticsEngine,
    private val sound: SoundEngine,
    private val designPreferences: DesignPreferences
) {
    private val throttle = FeedbackThrottle()

    fun warmup() {
        if (designPreferences.syncDialSoundEnabled) {
            sound.preload()
        }
    }

    fun onDialDetent(isMajor: Boolean, view: View? = null, nowNanos: Long = System.nanoTime()) {
        val allowed = if (isMajor) throttle.shouldEmitMajor(nowNanos) else throttle.shouldEmitMinor(nowNanos)
        if (!allowed) return
        val cue = if (isMajor) TactileCue.MAJOR_TICK else TactileCue.MINOR_TICK
        emit(cue, view)
    }

    fun onPresetSnap(view: View? = null) = emit(TactileCue.PRESET_SNAP, view)

    fun onBoundaryBump(view: View? = null) = emit(TactileCue.BOUNDARY_BUMP, view)

    fun onLockConfirm(view: View? = null) = emit(TactileCue.LOCK_CONFIRM, view)

    fun onToggleChange(enabled: Boolean, view: View? = null) {
        emit(if (enabled) TactileCue.TOGGLE_ON else TactileCue.TOGGLE_OFF, view)
    }

    fun resetBurstLimiter() = throttle.reset()

    private fun emit(cue: TactileCue, view: View?) {
        if (designPreferences.syncDialHapticsEnabled) {
            haptics.perform(cue, view)
        }
        if (designPreferences.syncDialSoundEnabled) {
            sound.play(cue)
        }
    }
}

val LocalFocusFeedback = staticCompositionLocalOf<FocusFeedbackController?> { null }
