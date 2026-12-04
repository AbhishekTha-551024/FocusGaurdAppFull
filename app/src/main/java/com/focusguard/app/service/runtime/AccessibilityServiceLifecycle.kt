package com.focusguard.app.service.runtime

import android.accessibilityservice.AccessibilityServiceInfo
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import com.focusguard.app.BuildConfig
import com.focusguard.app.core.common.constants.Timings
import com.focusguard.app.core.database.entity.EventType
import com.focusguard.app.core.datastore.DirectBootStorage
import com.focusguard.app.domain.policy.AccessibilityDisablePolicy
import com.focusguard.app.service.FocusGuardAccessibilityService
import com.focusguard.app.service.utils.ClassNameMatchers
import com.focusguard.app.service.utils.OemScanWindowPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val TAG = "FocusGuardService"

/**
 * Lifecycle side effects for [FocusGuardAccessibilityService].
 *
 * Phase 5 split: `onServiceConnected`, CE/DE cache initialization and the unbind/destroy
 * teardown bodies moved here verbatim. The service keeps the Android overrides and calls
 * these methods in the same order as before.
 */
internal class AccessibilityServiceLifecycle(
    private val service: FocusGuardAccessibilityService,
    private val runtime: ServiceRuntime
) {
    private val deps get() = runtime.deps

    private var isCeStorageInitialized = false

    fun onConnected() {
        if (BuildConfig.DEBUG) {
            Log.i("FG:Boot", "onServiceConnected start t=${SystemClock.elapsedRealtime()}")
        }
        // ── PHASE 1: Guards-ready work FIRST (zero blocking IPC or Room/DataStore) ──
        FocusGuardAccessibilityService.bindInstance(service)
        deps.overlayManager.setServiceContext(service)
        deps.startupReadiness.beginAccessibilityConnection()
        deps.deviceAdminManager.preWarmFromDeCache()
        loadDirectBootDeCaches()
        deps.rulesSnapshotSynchronizer.preloadFromDeCache(markReady = true)
        applyServiceInfo()

        val now = SystemClock.elapsedRealtime()
        val elapsedSinceLastAlive = if (runtime.timestamps.lastAliveTimestamp > 0L) now - runtime.timestamps.lastAliveTimestamp else 0L
        val isUnexpectedRestart = elapsedSinceLastAlive in 1..45_000L
        val eventType = if (isUnexpectedRestart) EventType.SERVICE_RESTARTED_UNEXPECTEDLY else EventType.SERVICE_CONNECTED
        val lastPkg = runtime.foregroundSessionTracker.currentPackage ?: "unknown"
        runtime.timestamps.lastAliveTimestamp = now

        // ── PHASE 2: Observers, loops, diagnostics, and sweeps AFTER guards-ready ─
        com.focusguard.app.service.utils.FgDiagnostics.logLifecycleEvent(
            service, "onServiceConnected", deps.globalActionGate.lastNavigationSentElapsed
        )
        Log.i(TAG, "AccessibilityService connected.")
        runtime.scope.launch {
            deps.ceStorageGate.awaitUnlocked()
            deps.repository.logEvent(
                eventType,
                "Service connected. Elapsed: ${elapsedSinceLastAlive}ms | LastFgPkg: $lastPkg"
            )
        }

        deps.serviceReceiverManager.registerEarlyReceivers(service)
        deps.serviceReceiverManager.registerNewAppReceiver(service)

        // Reconcile Device Admin cache off the main thread and refresh every 30s
        deps.deviceAdminManager.startPeriodicRefresh(runtime.scope)
        val isDirectBoot = com.focusguard.app.utils.AccessibilityStatusChecker.isDirectBootLocked(service)
        if (isDirectBoot) {
            Log.i(TAG, "Direct Boot detected during onServiceConnected -- DE guards active; deferring CE observers.")
            deps.serviceReceiverManager.registerUserUnlockedReceiver(service) {
                initCeStorageAndObservers()
            }
        } else {
            initCeStorageAndObservers()
        }

        // ── SETTINGS COOLDOWN: ONLY FOR CONNECTS THAT CAN BE MID-SCAN ───────
        // On an OEM-forced connect (or a manual re-enable while the user is still on the
        // Accessibility screen) the service reconnects while that Settings window is still up.
        // The very first accessibility event (arrives in < 100ms) is from that same
        // Settings screen. Without a cooldown, GUARD 4.1 fires handleSecurityTamper
        // immediately, sends HOME, and may trip an OEM anti-tapjacking watchdog.
        //
        // The window only changes WHICH response runs (see TamperResponsePolicy): an attempt on
        // our own accessibility toggle is still detected and still contested, just without a
        // global action. It used to be 10-12s and to swallow everything, which meant entering
        // Settings handed the user a free window on a plate -- blanking the setting is itself
        // what causes this connect.
        //
        // It is no longer armed on EVERY connect. A connect is not evidence of a scan -- it also
        // happens on boot, after an app update and after every programmatic heal -- and each
        // millisecond the window is open is a millisecond in which the cloning, hide-apps and
        // private-space guards answer SILENT. The scanner's real fingerprints (GUARD 1.15a and
        // AccessibilityStateObserver) still arm the full window on their own evidence.
        val activeRoot = try {
            service.rootInActiveWindow
        } catch (_: Throwable) {
            null
        }
        val foregroundPackage = activeRoot?.let { root ->
            try {
                root.packageName?.toString()
            } catch (_: Throwable) {
                null
            }
        }
        val isSettingsOrBlankFg = foregroundPackage.isNullOrBlank() ||
            ClassNameMatchers.isSettingsOrA11yPackage(foregroundPackage)
        if (AccessibilityDisablePolicy.shouldArmPostEnableSettle(isSettingsOrBlankFg, isUnexpectedRestart)) {
            runtime.timestamps.enableSettleUntilElapsed = now + Timings.POST_ENABLE_SETTLE_WINDOW_MS
            Log.i(TAG, "onServiceConnected: post-enable detail settle window armed (+${Timings.POST_ENABLE_SETTLE_WINDOW_MS}ms)")
        }
        if (OemScanWindowPolicy.shouldArmOnConnect(foregroundPackage, isUnexpectedRestart)) {
            val windowMs = com.focusguard.app.core.common.constants.Timings.POST_CONNECT_OEM_SCAN_WINDOW_MS
            FocusGuardAccessibilityService.markOemScanActive(windowMs)
            Log.i(TAG, "onServiceConnected: post-connect OEM scan arm +${windowMs}ms (fg=$foregroundPackage, isUnexpectedRestart=$isUnexpectedRestart)")
        } else {
            Log.i(TAG, "onServiceConnected: post-connect blindfold skipped (fg=$foregroundPackage is not a Settings/OEM screen)")
        }

        runtime.sweep.evaluateSettingsOnConnectOrRetry(activeRoot)

        // SWEEP ON RECONNECT: Delayed by 3s on every connect.
        // Live events arrive within < 100ms -- the OEM scan window keeps their response safe.
        // Sweep runs at 3s to catch any blocked app that was open BEFORE the service started.
        runtime.mainHandler.postDelayed({ runtime.sweep.sweepActiveWindowOnConnect() }, 3000L)
        if (BuildConfig.DEBUG) {
            Log.i("FG:Boot", "onServiceConnected end t=${SystemClock.elapsedRealtime()}")
        }
    }

    private fun applyServiceInfo() {
        val info = AccessibilityServiceInfo().apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
                AccessibilityEvent.TYPE_VIEW_CLICKED or
                AccessibilityEvent.TYPE_VIEW_LONG_CLICKED or
                AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED or
                // SECURITY FIX (AGENTS Rule 8): TYPE_WINDOWS_CHANGED is required so that
                // MultiWindowGuard.checkAndInterceptMultiWindow() actually receives split-screen
                // and PiP window events. Without this flag the OS never delivers these events
                // and the entire multi-window block path is silently bypassed.
                AccessibilityEvent.TYPE_WINDOWS_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            flags = AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
                AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
            notificationTimeout =
                com.focusguard.app.core.common.constants.Timings.A11Y_EVENT_BATCH_WINDOW_MS
        }
        service.serviceInfo = info
    }

    private fun initCeStorageAndObservers() {
        if (isCeStorageInitialized) return
        isCeStorageInitialized = true
        Log.i(TAG, "Initializing CE storage observers (Room, DataStore, Sessions).")

        // Start unified RulesSnapshot synchronizer
        deps.rulesSnapshotSynchronizer.start(runtime.scope)

        // Force-sync uninstall protection from DataStore to eliminate startup race window
        deps.repository.refreshUninstallProtectionNow()


        // The Settings toggle detector lives in FocusGuardApplication (process-level) so it
        // survives this service being unbound.

        // Reactively observe Room blocked apps to keep memory cache synchronized
        runtime.scope.launch {
            deps.repository.blockedApps.collect { list ->
                runtime.blockedPackages.clear()
                runtime.blockedPackages.addAll(list.map { it.packageName.lowercase() })
                runtime.blockedPackages.addAll(list.map { it.packageName })
                Log.i(TAG, "Blocked apps cache synchronized: ${runtime.blockedPackages.size} apps blocked")
            }
        }

        // Refresh exceeded time limits off the main thread to avoid blocking UsageStats IPC
        runtime.scope.launch(Dispatchers.IO) {
            deps.repository.refreshExceededTimeLimits()
        }

        // Immediately synchronize in-memory blocked keywords
        val fastKeywords = deps.repository.getFastBlockedKeywords()
        if (fastKeywords.isNotEmpty()) {
            deps.keywordBlocker.updateKeywords(fastKeywords)
            Log.i(TAG, "Fast blocked keywords pre-populated: ${fastKeywords.size} keywords")
        }

        // Reactively observe Room blocked keywords & domains
        runtime.scope.launch {
            deps.repository.blockedKeywordsSet.collect { keywords ->
                deps.keywordBlocker.updateKeywords(keywords)
                Log.i(TAG, "Blocked keywords synchronized: ${keywords.size} keywords active")
            }
        }

        // Reactively observe Deep Focus Lockdown state to auto-mount lock screen on session start
        if (deps.sessionBlockManager.isSessionCurrentlyActive()) {
            val currentPkg = runtime.foregroundSessionTracker.currentPackage
            val isAllowed = currentPkg != null && (deps.sessionBlockManager.isAlwaysAllowedPackage(currentPkg) || deps.sessionBlockManager.suitcasePackages.contains(currentPkg.lowercase()))
            if (!isAllowed) {
                com.focusguard.app.feature.session.ui.SessionLockActivity.start(service)
            }
        }

        runtime.scope.launch {
            deps.sessionBlockManager.sessionStateFlow.collect { state ->
                if (state.isActive) {
                    val currentPkg = runtime.foregroundSessionTracker.currentPackage
                    val isAllowed = currentPkg != null && (deps.sessionBlockManager.isAlwaysAllowedPackage(currentPkg) || deps.sessionBlockManager.suitcasePackages.contains(currentPkg.lowercase()))
                    if (!isAllowed) {
                        com.focusguard.app.feature.session.ui.SessionLockActivity.start(service)
                    }
                }
            }
        }
    }

    private fun loadDirectBootDeCaches() {
        try {
            val dePrefs = DirectBootStorage.deCache(service)
            val deBlocked = dePrefs.getStringSet("blocked_packages", emptySet()) ?: emptySet()
            runtime.blockedPackages.clear()
            runtime.blockedPackages.addAll(deBlocked.map { it.lowercase() })
            runtime.blockedPackages.addAll(deBlocked)
            val isDeProtected = dePrefs.getBoolean("uninstall_protection_enabled", false)
            Log.i(TAG, "Direct Boot DE cache loaded: ${runtime.blockedPackages.size} packages, uninstallProtection=$isDeProtected")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load DE cache in Direct Boot: ${e.message}", e)
        }
    }

    fun onInterrupt() {
        com.focusguard.app.service.utils.FgDiagnostics.logLifecycleEvent(
            service, "onInterrupt", deps.globalActionGate.lastNavigationSentElapsed
        )
        Log.w(TAG, "AccessibilityService interrupted by system.")
        deps.browserHeartbeatTracker.stopHeartbeat()
        runtime.foregroundSessionTracker.cancelForegroundPolling()
        // Do NOT call clearServiceContext() here -- onInterrupt is temporary feedback interruption;
        // service is still alive and bound. Only onUnbind or onDestroy clears context.
        deps.overlayManager.setServiceContext(service)
    }

    fun onUnbind() {
        com.focusguard.app.service.utils.FgDiagnostics.logLifecycleEvent(
            service, "onUnbind", deps.globalActionGate.lastNavigationSentElapsed
        )
        Log.w(TAG, "AccessibilityService unbound.")
        runtime.sweep.cancelPending()
        runtime.tamperDelegate.cancelPending()
        deps.startupReadiness.markAccessibilityDisconnected()
        deps.browserHeartbeatTracker.stopHeartbeat()
        runtime.foregroundSessionTracker.cancelForegroundPolling()
        deps.overlayManager.clearServiceContext()
        deps.serviceReceiverManager.unregisterOnUnbind(service)
        Log.i(TAG, "AccessibilityService: onUnbind completed.")
    }

    fun onDestroySideEffects() {
        com.focusguard.app.service.utils.FgDiagnostics.logLifecycleEvent(
            service, "onDestroy", deps.globalActionGate.lastNavigationSentElapsed
        )
        deps.browserHeartbeatTracker.stopHeartbeat()
        runtime.sweep.cancelPending()
        runtime.tamperDelegate.cancelPending()
        runtime.foregroundSessionTracker.cancelAll()
        deps.overlayManager.clearServiceContext()
        deps.serviceReceiverManager.unregisterAll(service)
        FocusGuardAccessibilityService.unbindInstance()
        deps.startupReadiness.markAccessibilityDisconnected()
        deps.mindfulPauseHandler.cancelAll()
        deps.autoBlockHandler.clearCache()
        deps.deviceAdminManager.stopPeriodicRefresh()
    }
}
