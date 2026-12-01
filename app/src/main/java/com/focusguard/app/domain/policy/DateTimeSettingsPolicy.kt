package com.focusguard.app.domain.policy

/**
 * Outcome of evaluating whether opening the system Date & time settings screen should be blocked.
 */
sealed interface DateTimeSettingsDecision {
    data object Allow : DateTimeSettingsDecision
    data class Block(val reason: String) : DateTimeSettingsDecision
}

/**
 * Pure Kotlin decision table for guarding system Date & time settings.
 * Zero android.* dependencies.
 *
 * Blocks only when protection (or a Deep Focus session) is active, automatic date & time is ON,
 * the current screen is a Date & time settings screen, and no authorized teardown is running.
 * When automatic date & time is OFF, the page remains reachable so the user is never trapped.
 */
object DateTimeSettingsPolicy {

    const val REASON_DATE_TIME_PROTECTED = "System Date & time settings blocked while protection is active"

    fun evaluate(
        isUninstallProtectionEnabled: Boolean,
        isTimedLockExpired: Boolean,
        isDeepFocusSessionActive: Boolean,
        isAutoTimeEnabled: Boolean,
        isAuthorizedTeardown: Boolean,
        isDateTimeScreen: Boolean
    ): DateTimeSettingsDecision {
        if (!isDateTimeScreen) return DateTimeSettingsDecision.Allow
        if (isAuthorizedTeardown) return DateTimeSettingsDecision.Allow
        if (!isAutoTimeEnabled) return DateTimeSettingsDecision.Allow
        val isProtectionActive = isUninstallProtectionEnabled && !isTimedLockExpired
        if (!isProtectionActive && !isDeepFocusSessionActive) return DateTimeSettingsDecision.Allow
        return DateTimeSettingsDecision.Block(REASON_DATE_TIME_PROTECTED)
    }

    fun isBlockDue(lastBlockElapsedMs: Long, nowElapsedMs: Long, debounceMs: Long): Boolean {
        if (lastBlockElapsedMs <= 0L || nowElapsedMs < lastBlockElapsedMs) return true
        return nowElapsedMs - lastBlockElapsedMs >= debounceMs
    }
}
