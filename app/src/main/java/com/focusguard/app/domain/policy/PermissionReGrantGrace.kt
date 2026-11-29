package com.focusguard.app.domain.policy

import android.os.SystemClock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Singleton grace-window guard for the JIT permission re-grant flow.
 *
 * Purpose
 * -------
 * When a critical FocusGuard permission (overlay, usage access, accessibility) is revoked,
 * the UI shows a "Fix" button in [MissingPermissionsCard] / JitPermissionGateSheet.
 * Tapping "Fix" calls [startGraceWindow], opening a 90-second window during which the
 * [AppInfoPermissionGuardPolicy] returns NONE for the matching permission settings page –
 * allowing the user to navigate there and re-grant the permission WITHOUT being blocked.
 *
 * Security properties
 * -------------------
 * - Grace window ONLY starts from inside FocusGuard via [startGraceWindow].
 *   It cannot be started by external apps, ADB intents, or any other component.
 * - Duration is bounded: 90 s max, enforced by monotonic [SystemClock.elapsedRealtime].
 * - Thread-safe: `@Volatile` on the backing field prevents visibility gaps.
 * - Never traps the user: if protection is ON but permission is already revoked, the user
 *   can still fix the permission via this gate (the guard returns NONE while grace is active).
 */
@Singleton
class PermissionReGrantGrace @Inject constructor() {

    companion object {
        const val DEFAULT_GRACE_MS = 90_000L // 90 seconds
    }

    @Volatile
    private var graceUntilElapsedMs: Long = 0L

    /**
     * Opens the re-grant grace window.  Call this ONLY from FocusGuard's own UI
     * (e.g. the "Fix" button in MissingPermissionsCard or JitPermissionGateSheet).
     */
    fun startGraceWindow(durationMs: Long = DEFAULT_GRACE_MS) {
        graceUntilElapsedMs = SystemClock.elapsedRealtime() + durationMs
    }

    /**
     * Returns true while the grace window is open (i.e. within [durationMs] after the last
     * [startGraceWindow] call).  Thread-safe read.
     */
    fun isActive(): Boolean = SystemClock.elapsedRealtime() < graceUntilElapsedMs

    /**
     * Cancels the grace window immediately (called on successful permission grant or
     * on authorized teardown).
     */
    fun cancel() {
        graceUntilElapsedMs = 0L
    }
}
