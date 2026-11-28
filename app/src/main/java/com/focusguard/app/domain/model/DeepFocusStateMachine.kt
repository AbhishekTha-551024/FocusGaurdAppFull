package com.focusguard.app.domain.model

import kotlin.math.abs

enum class DeepFocusPhase {
    IDLE,
    ACTIVE,
    PAUSED_ALLOWLIST,
    EXPIRED,
    ABORTED
}

data class DeepFocusClockSample(
    val wallMs: Long,
    val elapsedRealtimeMs: Long,
    val bootCount: Int = -1
)

data class DeepFocusLedgerSnapshot(
    val isActive: Boolean = false,
    val startWallMs: Long = 0L,
    val endWallMs: Long = 0L,
    val startElapsedMs: Long = 0L,
    val durationMs: Long = 0L,
    val accruedMs: Long = 0L,
    val anchorElapsedMs: Long = 0L,
    val anchorBootIdMs: Long = 0L,
    val anchorBootCount: Int = -1,
    val totalMinutes: Int = 25
)

data class DeepFocusEvaluation(
    val phase: DeepFocusPhase,
    val updatedSnapshot: DeepFocusLedgerSnapshot,
    val remainingMs: Long,
    val displayEndWallMs: Long,
    val didReanchor: Boolean
)

/**
 * Pure Kotlin state machine and monotonic session ledger for Deep Focus Lockdown.
 *
 * Uses [DeepFocusClockSample.elapsedRealtimeMs] plus optional boot-count identity so wall-clock
 * jumps (manual date/time edits or timezone changes) cannot expire or stretch an active session,
 * and reboots never credit an unverified offline gap beyond [MAX_REBOOT_CREDIT_MS].
 */
object DeepFocusStateMachine {
    const val MAX_REBOOT_CREDIT_MS = 30_000L
    private const val BOOT_ID_DRIFT_TOLERANCE_MS = 5_000L

    fun start(
        durationMinutes: Int,
        now: DeepFocusClockSample
    ): DeepFocusLedgerSnapshot {
        val clampedMinutes = durationMinutes.coerceIn(1, 720)
        val durationMs = clampedMinutes * 60_000L
        val elapsed = now.elapsedRealtimeMs.coerceAtLeast(0L)
        return DeepFocusLedgerSnapshot(
            isActive = true,
            startWallMs = now.wallMs,
            endWallMs = now.wallMs + durationMs,
            startElapsedMs = elapsed,
            durationMs = durationMs,
            accruedMs = 0L,
            anchorElapsedMs = elapsed,
            anchorBootIdMs = now.wallMs - elapsed,
            anchorBootCount = now.bootCount,
            totalMinutes = clampedMinutes
        )
    }

    fun evaluate(
        snapshot: DeepFocusLedgerSnapshot,
        now: DeepFocusClockSample,
        inAllowlistSurface: Boolean = false,
        manuallyAborted: Boolean = false
    ): DeepFocusEvaluation {
        if (manuallyAborted) {
            return DeepFocusEvaluation(
                phase = DeepFocusPhase.ABORTED,
                updatedSnapshot = snapshot.copy(isActive = false),
                remainingMs = 0L,
                displayEndWallMs = now.wallMs,
                didReanchor = true
            )
        }
        if (!snapshot.isActive || snapshot.durationMs <= 0L) {
            return DeepFocusEvaluation(
                phase = DeepFocusPhase.IDLE,
                updatedSnapshot = snapshot.copy(isActive = false),
                remainingMs = 0L,
                displayEndWallMs = now.wallMs,
                didReanchor = false
            )
        }

        val nowElapsed = now.elapsedRealtimeMs.coerceAtLeast(0L)
        val nowBootId = now.wallMs - nowElapsed
        val hasValidBootCounts = snapshot.anchorBootCount >= 0 && now.bootCount >= 0
        val sameBootByCount = hasValidBootCounts &&
            snapshot.anchorBootCount == now.bootCount &&
            nowElapsed >= snapshot.anchorElapsedMs
        val sameBootByChain = !hasValidBootCounts &&
            nowElapsed >= snapshot.anchorElapsedMs &&
            abs(nowBootId - snapshot.anchorBootIdMs) < BOOT_ID_DRIFT_TOLERANCE_MS

        val wallClockShifted = abs(nowBootId - snapshot.anchorBootIdMs) >= BOOT_ID_DRIFT_TOLERANCE_MS
        val accruedDelta: Long
        val bootResetOrTampered: Boolean
        if (sameBootByCount || sameBootByChain) {
            accruedDelta = nowElapsed - snapshot.anchorElapsedMs
            bootResetOrTampered = false
        } else {
            accruedDelta = nowElapsed.coerceAtMost(MAX_REBOOT_CREDIT_MS)
            bootResetOrTampered = true
        }

        val totalAccrued = (snapshot.accruedMs + accruedDelta).coerceAtLeast(0L)
        val remainingMs = (snapshot.durationMs - totalAccrued).coerceAtLeast(0L)
        val displayEndWallMs = now.wallMs + remainingMs

        if (remainingMs == 0L) {
            val expiredSnapshot = snapshot.copy(
                isActive = false,
                endWallMs = now.wallMs,
                accruedMs = snapshot.durationMs,
                anchorElapsedMs = nowElapsed,
                anchorBootIdMs = nowBootId,
                anchorBootCount = if (now.bootCount >= 0) now.bootCount else snapshot.anchorBootCount
            )
            return DeepFocusEvaluation(
                phase = DeepFocusPhase.EXPIRED,
                updatedSnapshot = expiredSnapshot,
                remainingMs = 0L,
                displayEndWallMs = now.wallMs,
                didReanchor = bootResetOrTampered || wallClockShifted
            )
        }

        val didReanchor = bootResetOrTampered || wallClockShifted
        val updatedSnapshot = if (didReanchor) {
            snapshot.copy(
                endWallMs = displayEndWallMs,
                accruedMs = totalAccrued,
                anchorElapsedMs = nowElapsed,
                anchorBootIdMs = nowBootId,
                anchorBootCount = if (now.bootCount >= 0) now.bootCount else snapshot.anchorBootCount
            )
        } else {
            snapshot.copy(endWallMs = displayEndWallMs)
        }

        val phase = if (inAllowlistSurface) {
            DeepFocusPhase.PAUSED_ALLOWLIST
        } else {
            DeepFocusPhase.ACTIVE
        }

        return DeepFocusEvaluation(
            phase = phase,
            updatedSnapshot = updatedSnapshot,
            remainingMs = remainingMs,
            displayEndWallMs = displayEndWallMs,
            didReanchor = didReanchor
        )
    }
}

object DeepFocusDurationPicker {
    val PRESET_MINUTES = listOf(2, 5, 15, 25, 45, 60, 90, 120, 180)

    /** Decrements minutes cleanly without wrapping 0 -> 59. */
    fun decrementMinutes(selectedMinutes: Int): Int = (selectedMinutes - 1).coerceAtLeast(0)

    /** Increments minutes cleanly up to 59. */
    fun incrementMinutes(selectedMinutes: Int): Int = (selectedMinutes + 1).coerceAtMost(59)
}
