package com.focusguard.app.domain.policy

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Singleton grace-window guard for the JIT permission re-grant flow.
 *
 * Purpose
 * -------
 * When a critical FocusGuard permission (usage access or accessibility) is revoked, the
 * just-in-time permission gate can open a 90-second window during which the
 * [AppInfoPermissionGuardPolicy] returns NONE for the matching permission settings page –
 * allowing the user to navigate there and re-grant the permission WITHOUT being blocked.
 *
 * Security properties
 * -------------------
 * - Grace window ONLY starts from inside FocusGuard via [startGraceWindow].
 *   It cannot be started by external apps, ADB intents, or any other component.
 * - Duration is bounded to 90 seconds and uses an injected monotonic clock.
 * - Thread-safe: `@Volatile` on the backing field prevents visibility gaps.
 * - Never traps the user: if protection is ON but permission is already revoked, the user
 *   can still fix the permission via this gate (the guard returns NONE while grace is active).
 */
@Singleton
class PermissionReGrantGrace @Inject constructor(
    private val clock: MonotonicClock
) {

    companion object {
        const val DEFAULT_GRACE_MS = 90_000L // 90 seconds
    }

    @Volatile
    private var graceUntilElapsedMs: Long = 0L

    /**
     * Opens the re-grant grace window. Call only from the just-in-time permission gate.
     */
    fun startGraceWindow(durationMs: Long = DEFAULT_GRACE_MS) {
        require(durationMs in 1L..DEFAULT_GRACE_MS)
        graceUntilElapsedMs = clock.elapsedRealtimeMs() + durationMs
    }

    /**
     * Returns true while the grace deadline has not elapsed. Thread-safe read.
     */
    fun isActive(): Boolean = clock.elapsedRealtimeMs() < graceUntilElapsedMs

    /**
     * Cancels the grace window immediately (called on successful permission grant or
     * on authorized teardown).
     */
    fun cancel() {
        graceUntilElapsedMs = 0L
    }
}
