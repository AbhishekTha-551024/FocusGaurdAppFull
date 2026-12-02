package com.focusguard.app.domain.policy

object MindfulTimingPolicy {
    const val DEFAULT_BREATH_SECONDS = 6
    const val DEFAULT_ALLOWANCE_MINUTES = 5
    val breathSecondsRange = 6..300
    val allowanceMinutesRange = 1..60

    private const val MILLIS_PER_SECOND = 1_000L
    private const val MIN_WATCHDOG_SECONDS = 180
    private const val DECISION_WINDOW_SECONDS = 30

    fun isBreathSecondsValid(value: Int): Boolean = value in breathSecondsRange
    fun isAllowanceMinutesValid(value: Int): Boolean = value in allowanceMinutesRange
    fun coerceBreathSeconds(value: Int): Int = value.coerceIn(breathSecondsRange)
    fun coerceAllowanceMinutes(value: Int): Int = value.coerceIn(allowanceMinutesRange)

    fun breathDeadline(startElapsedMs: Long, seconds: Int): Long =
        startElapsedMs + coerceBreathSeconds(seconds) * MILLIS_PER_SECOND

    fun remainingBreathSeconds(deadlineElapsedMs: Long, nowElapsedMs: Long): Int {
        val remainingMs = (deadlineElapsedMs - nowElapsedMs).coerceAtLeast(0L)
        return ((remainingMs + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND).toInt()
    }

    fun millisUntilBreathTick(deadlineElapsedMs: Long, nowElapsedMs: Long): Long {
        val remainingMs = (deadlineElapsedMs - nowElapsedMs).coerceAtLeast(0L)
        return if (remainingMs == 0L) 0L else (remainingMs - 1) % MILLIS_PER_SECOND + 1
    }

    fun canGrantSession(deadlineElapsedMs: Long, nowElapsedMs: Long, selectedMinutes: Int?): Boolean =
        nowElapsedMs >= deadlineElapsedMs && selectedMinutes != null && isAllowanceMinutesValid(selectedMinutes)

    fun watchdogMillis(breathSeconds: Int): Long =
        maxOf(MIN_WATCHDOG_SECONDS, coerceBreathSeconds(breathSeconds) + DECISION_WINDOW_SECONDS) * MILLIS_PER_SECOND
}
