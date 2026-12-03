package com.focusguard.app.sync

/**
 * Keeps controls hidden until the first local settings snapshot and any initial cloud restore
 * have settled, so controls never animate through stale values at startup.
 */
object CloudSyncStartupGate {
    const val DEFAULT_SYNC_TIMEOUT_MS = 4_000L

    fun shouldWaitForSettings(
        isAuthResolved: Boolean,
        isSignedIn: Boolean,
        isLocalSettingsReady: Boolean,
        syncStatus: SyncStatus,
        isTimedOut: Boolean = false
    ): Boolean {
        if (!isAuthResolved || !isLocalSettingsReady) return true
        if (!isSignedIn || isTimedOut) return false
        return syncStatus != SyncStatus.SYNCED && syncStatus != SyncStatus.ERROR
    }
}
