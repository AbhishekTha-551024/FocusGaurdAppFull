package com.focusguard.app.core.designsystem.feedback

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Hardware-primitive haptic engine using API 31+ VibrationEffect.Composition when supported,
 * gracefully degrading to View haptic constants and short crisp VibrationEffect waveforms.
 */
@Singleton
class AndroidHapticsEngine @Inject constructor(
    @ApplicationContext private val context: Context
) : HapticsEngine {

    private val hapticExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private val supportsLowTick: Boolean by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            vibrator?.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_LOW_TICK) == true
        } else {
            false
        }
    }

    private val supportsTickAndClick: Boolean by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            vibrator?.areAllPrimitivesSupported(
                VibrationEffect.Composition.PRIMITIVE_TICK,
                VibrationEffect.Composition.PRIMITIVE_CLICK
            ) == true
        } else {
            false
        }
    }

    override fun perform(cue: TactileCue, view: View?) {
        val vib = vibrator
        val canUsePrimitive = vib != null && vib.hasVibrator() && (
            supportsTickAndClick ||
                ((cue == TactileCue.MINOR_TICK || cue == TactileCue.TOGGLE_OFF) && supportsLowTick)
            )
        if (canUsePrimitive && vib != null) {
            hapticExecutor.execute { performPrimitiveIfSupported(vib, cue) }
            return
        }
        if (view != null && performViewFallback(view, cue)) {
            return
        }
        if (vib != null && vib.hasVibrator()) {
            hapticExecutor.execute { performLegacyWaveform(vib, cue) }
        }
    }

    private fun performPrimitiveIfSupported(vib: Vibrator, cue: TactileCue): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        val composition = VibrationEffect.startComposition()
        when (cue) {
            TactileCue.MINOR_TICK, TactileCue.TOGGLE_OFF -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && supportsLowTick) {
                    composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.35f)
                } else if (supportsTickAndClick) {
                    composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.25f)
                } else {
                    return false
                }
            }
            TactileCue.MAJOR_TICK, TactileCue.TOGGLE_ON -> {
                if (!supportsTickAndClick) return false
                composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.55f)
            }
            TactileCue.PRESET_SNAP -> {
                if (!supportsTickAndClick) return false
                composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.72f)
            }
            TactileCue.BOUNDARY_BUMP -> {
                if (!supportsTickAndClick) return false
                composition.addPrimitive(PRIMITIVE_THUD_OR_FALLBACK, 0.8f)
            }
            TactileCue.LOCK_CONFIRM -> {
                if (!supportsTickAndClick) return false
                composition
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.5f)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.9f, 28)
            }
        }
        vib.vibrate(composition.compose())
        return true
    }

    private fun performViewFallback(view: View, cue: TactileCue): Boolean {
        val constant = when (cue) {
            TactileCue.MINOR_TICK, TactileCue.TOGGLE_OFF -> HapticFeedbackConstants.CLOCK_TICK
            TactileCue.MAJOR_TICK, TactileCue.TOGGLE_ON ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    HapticFeedbackConstants.SEGMENT_TICK
                } else {
                    HapticFeedbackConstants.CLOCK_TICK
                }
            TactileCue.PRESET_SNAP, TactileCue.LOCK_CONFIRM ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    HapticFeedbackConstants.CONFIRM
                } else {
                    HapticFeedbackConstants.LONG_PRESS
                }
            TactileCue.BOUNDARY_BUMP ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    HapticFeedbackConstants.REJECT
                } else {
                    HapticFeedbackConstants.CONTEXT_CLICK
                }
        }
        return view.performHapticFeedback(constant)
    }

    private fun performLegacyWaveform(vib: Vibrator, cue: TactileCue) {
        val durationMs = when (cue) {
            TactileCue.MINOR_TICK, TactileCue.TOGGLE_OFF -> 6L
            TactileCue.MAJOR_TICK, TactileCue.TOGGLE_ON -> 12L
            TactileCue.PRESET_SNAP -> 16L
            TactileCue.BOUNDARY_BUMP -> 22L
            TactileCue.LOCK_CONFIRM -> 28L
        }
        val amplitude = when (cue) {
            TactileCue.MINOR_TICK -> 48
            TactileCue.TOGGLE_OFF -> 60
            TactileCue.MAJOR_TICK, TactileCue.TOGGLE_ON -> 115
            TactileCue.PRESET_SNAP -> 150
            TactileCue.BOUNDARY_BUMP -> 190
            TactileCue.LOCK_CONFIRM -> 220
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vib.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
        }
    }

    private companion object {
        val PRIMITIVE_THUD_OR_FALLBACK: Int =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibrationEffect.Composition.PRIMITIVE_LOW_TICK
            } else {
                VibrationEffect.Composition.PRIMITIVE_CLICK
            }
    }
}
