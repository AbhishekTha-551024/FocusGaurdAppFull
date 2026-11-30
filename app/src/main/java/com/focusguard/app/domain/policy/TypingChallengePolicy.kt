package com.focusguard.app.domain.policy

interface TypingChallengeClock {
    fun elapsedMillis(): Long
    fun dayKey(): String
}

interface TypingAttemptLedger {
    fun count(dayKey: String): Int
    fun recordStart(dayKey: String): Int
}

class TypingChallengePolicy(private val clock: TypingChallengeClock) {
    fun nowMillis(): Long = clock.elapsedMillis()

    fun startAttemptMillis(): Long = nowMillis()

    fun secondsRemaining(startedAtMillis: Long?): Int =
        secondsUntil(startedAtMillis, ATTEMPT_SECONDS)

    fun penaltySecondsRemaining(startedAtMillis: Long?): Int =
        if (startedAtMillis == null) 0 else secondsUntil(startedAtMillis, PENALTY_SECONDS)

    fun attemptsToday(ledger: TypingAttemptLedger): Int = ledger.count(clock.dayKey())

    fun recordAttempt(ledger: TypingAttemptLedger): Int = ledger.recordStart(clock.dayKey())

    fun edit(previous: String, incoming: String): String? {
        val sanitized = incoming.replace("\n", "")
        val isSingleAppend = sanitized.length == previous.length + MAX_ALLOWED_DELTA &&
            sanitized.startsWith(previous)
        val isSingleBackspace = sanitized.length == previous.length - MAX_ALLOWED_DELTA &&
            previous.startsWith(sanitized)
        return sanitized.takeIf { it == previous || isSingleAppend || isSingleBackspace }
    }

    fun canConfirm(typed: String, target: String, startedAtMillis: Long?, penaltyAtMillis: Long?): Boolean =
        startedAtMillis != null && typed == target &&
            secondsRemaining(startedAtMillis) > 0 && penaltySecondsRemaining(penaltyAtMillis) == 0

    fun matchingPrefix(typed: String, target: String): Int {
        val end = minOf(typed.length, target.length)
        return (0 until end).firstOrNull { typed[it] != target[it] } ?: end
    }

    private fun secondsUntil(startedAtMillis: Long?, limitSeconds: Int): Int {
        if (startedAtMillis == null) return limitSeconds
        val elapsed = nowMillis() - startedAtMillis
        if (elapsed < 0) return 0
        return (limitSeconds - elapsed / MILLIS_PER_SECOND).coerceAtLeast(0).toInt()
    }

    companion object {
        const val ATTEMPT_SECONDS = 180
        const val PENALTY_SECONDS = 30
        const val MILLIS_PER_SECOND = 1_000L
        private const val MAX_ALLOWED_DELTA = 1
    }
}
