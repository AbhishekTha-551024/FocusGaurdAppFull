package com.focusguard.app.domain.policy

import kotlin.math.abs

data class TimeSample(
    val wallMs: Long,
    val elapsedRealtimeMs: Long,
    val bootCount: Int,
    val isAutoTimeEnabled: Boolean,
    val isAutoTimeZoneEnabled: Boolean
)

enum class TimeTamperVerdict {
    CLEAN,
    REBOOTED,
    TAMPERED_ROLLBACK,
    TAMPERED_MANUAL_JUMP
}

data class TimeTamperEvaluation(
    val verdict: TimeTamperVerdict,
    val updatedBaseline: TimeSample,
    val isTampered: Boolean
)

/**
 * Pure-Kotlin policy for detecting manual clock tampering without false-triggering on
 * automatic network time sync or travel timezone changes.
 */
object TimeTamperPolicy {
    const val ROLLBACK_THRESHOLD_MS = 30_000L
    const val FORWARD_JUMP_THRESHOLD_MS = 60_000L

    fun evaluate(
        baseline: TimeSample?,
        current: TimeSample,
        wasTampered: Boolean
    ): TimeTamperEvaluation {
        if (baseline == null) {
            return TimeTamperEvaluation(
                verdict = TimeTamperVerdict.CLEAN,
                updatedBaseline = current,
                isTampered = wasTampered
            )
        }

        val rebooted = isReboot(baseline, current)
        if (rebooted) {
            return TimeTamperEvaluation(
                verdict = TimeTamperVerdict.REBOOTED,
                updatedBaseline = current,
                isTampered = wasTampered
            )
        }

        val deltaReal = (current.elapsedRealtimeMs - baseline.elapsedRealtimeMs).coerceAtLeast(0L)
        val deltaWall = current.wallMs - baseline.wallMs

        if (deltaWall < -ROLLBACK_THRESHOLD_MS) {
            return TimeTamperEvaluation(
                verdict = TimeTamperVerdict.TAMPERED_ROLLBACK,
                updatedBaseline = baseline,
                isTampered = true
            )
        }

        val drift = deltaWall - deltaReal
        if (!current.isAutoTimeEnabled && drift > FORWARD_JUMP_THRESHOLD_MS) {
            return TimeTamperEvaluation(
                verdict = TimeTamperVerdict.TAMPERED_MANUAL_JUMP,
                updatedBaseline = baseline,
                isTampered = true
            )
        }

        return TimeTamperEvaluation(
            verdict = TimeTamperVerdict.CLEAN,
            updatedBaseline = current,
            isTampered = wasTampered
        )
    }

    /**
     * Handles system `ACTION_TIME_CHANGED` / `ACTION_TIMEZONE_CHANGED` broadcasts:
     * - Timezone-only change (`isTimeZoneOnly == true`) or automatic network time sync
     *   (`current.isAutoTimeEnabled == true`): re-anchors baseline cleanly without flagging tamper.
     * - Manual time edit (`isAutoTimeEnabled == false`): runs full [evaluate] so manual jumps
     *   are caught instead of wiping the baseline.
     */
    fun onSystemBroadcast(
        baseline: TimeSample?,
        current: TimeSample,
        wasTampered: Boolean,
        isTimeZoneOnly: Boolean
    ): TimeTamperEvaluation {
        if (isTimeZoneOnly || current.isAutoTimeEnabled) {
            return TimeTamperEvaluation(
                verdict = TimeTamperVerdict.CLEAN,
                updatedBaseline = current,
                isTampered = wasTampered
            )
        }
        return evaluate(baseline = baseline, current = current, wasTampered = wasTampered)
    }

    private fun isReboot(baseline: TimeSample, current: TimeSample): Boolean {
        if (baseline.bootCount >= 0 && current.bootCount >= 0) {
            return baseline.bootCount != current.bootCount ||
                current.elapsedRealtimeMs < baseline.elapsedRealtimeMs
        }
        return current.elapsedRealtimeMs < baseline.elapsedRealtimeMs
    }

    fun isAutoSyncDriftBenign(deltaWall: Long, deltaReal: Long, isAutoTimeEnabled: Boolean): Boolean =
        isAutoTimeEnabled && deltaWall >= -ROLLBACK_THRESHOLD_MS && abs(deltaWall - deltaReal) >= 0L
}
