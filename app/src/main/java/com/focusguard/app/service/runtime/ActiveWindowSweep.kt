package com.focusguard.app.service.runtime

import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.focusguard.app.BuildConfig
import com.focusguard.app.service.FocusGuardAccessibilityService
import com.focusguard.app.service.utils.ClassNameMatchers
import com.focusguard.app.service.utils.PackageClassifier
import com.focusguard.app.utils.SafeNodeUtils
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val TAG = "FocusGuardService"
private const val SETTINGS_CONNECT_RETRY_DELAY_MS = 150L

/**
 * Pure connect-time gate: returns true only when the active foreground window belongs to a
 * Settings package and no block overlay is already mounted. Never matches non-Settings packages.
 */
internal fun shouldEvaluateSettingsOnConnect(
    pkg: String?,
    isOverlayShowing: Boolean,
    isAccessibilityConnected: Boolean
): Boolean {
    if (!isAccessibilityConnected || isOverlayShowing) return false
    val lower = pkg?.trim()?.lowercase().orEmpty()
    if (lower.isEmpty()) return false
    return PackageClassifier.isSettingsPackage(lower)
}

internal fun shouldRetrySettingsOnConnect(initialPkg: String?): Boolean = initialPkg.isNullOrBlank()

/**
 * Connect-time and delayed reconnect window sweeps for [FocusGuardAccessibilityService].
 *
 * - Immediately at connect: evaluates Settings windows with the existing Settings guard policies
 *   (Accessibility detail, Device Admin deactivation, App Info destructive, Date & time, Battery)
 *   so an already-open guard page is blocked within 1s without blanket-blocking Settings.
 * - Delayed 3s after connect: feeds non-Settings foreground apps through the main router once.
 */
internal class ActiveWindowSweep(
    private val service: FocusGuardAccessibilityService,
    private val runtime: ServiceRuntime
) {
    private var settingsRetryJob: Job? = null

    fun cancelPending() {
        settingsRetryJob?.cancel()
        settingsRetryJob = null
    }

    fun evaluateSettingsOnConnectOrRetry(initialRoot: AccessibilityNodeInfo?) {
        cancelPending()
        if (initialRoot != null) {
            val initialPkg = try {
                initialRoot.packageName?.toString()
            } catch (_: Throwable) {
                null
            }
            if (!shouldRetrySettingsOnConnect(initialPkg)) {
                try {
                    evaluateSettingsWindowOnConnect(initialRoot)
                } finally {
                    SafeNodeUtils.safeRecycle(initialRoot)
                }
                return
            }
            SafeNodeUtils.safeRecycle(initialRoot)
        }
        settingsRetryJob = runtime.scope.launch {
            delay(SETTINGS_CONNECT_RETRY_DELAY_MS)
            if (!runtime.deps.startupReadiness.state.value.accessibilityConnected) return@launch
            val retryRoot = try {
                service.rootInActiveWindow
            } catch (_: Throwable) {
                null
            } ?: return@launch
            try {
                evaluateSettingsWindowOnConnect(retryRoot)
            } finally {
                SafeNodeUtils.safeRecycle(retryRoot)
            }
        }
    }

    /**
     * Evaluates an already-open Settings window at [onServiceConnected] using [SettingsEventHandler]
     * and existing allow-windows (`isOnboardingComplete`, `adminActivationAllowedUntil`,
     * `authorizedAdminTeardownUntil`). Never blocks non-guard Settings pages.
     *
     * Caller owns recycling [root].
     */
    fun evaluateSettingsWindowOnConnect(root: AccessibilityNodeInfo): Boolean {
        val pkg = try {
            root.packageName?.toString().orEmpty()
        } catch (_: Throwable) {
            ""
        }
        val isConnected = runtime.deps.startupReadiness.state.value.accessibilityConnected
        if (!shouldEvaluateSettingsOnConnect(pkg, runtime.deps.overlayManager.isOverlayShowing, isConnected)) {
            return false
        }
        val className = try {
            root.className?.toString().orEmpty()
        } catch (_: Throwable) {
            ""
        }
        val isDeviceAdminActive = service.isDeviceAdminActive()
        val isUninstallProtectionOn = runtime.deps.repository.isFastUninstallProtectionEnabled()
        val protectionWanted = isDeviceAdminActive && isUninstallProtectionOn
        val isOnboardingDone = runtime.deps.rulesSnapshotHolder.current.isOnboardingComplete ||
            runtime.deps.repository.isFastOnboardingComplete()
        var tampered = false
        val nowRealtime = SystemClock.elapsedRealtime()
        runtime.deps.settingsEventHandler.processSettingsEvent(
            service = service,
            rootNode = root,
            e = null,
            pkg = pkg,
            className = className,
            protectionWanted = protectionWanted,
            isDeviceAdminCurrentlyActive = isDeviceAdminActive,
            nowRealtime = nowRealtime,
            getCachedAppLabel = { service.cachedAppLabel(it) },
            onHandleSecurityTamper = { reason, toastMsg ->
                tampered = true
                service.handleSecurityTamper(reason, toastMsg)
            },
            isOnboardingComplete = isOnboardingDone,
            isWithinEnableSettleWindow = nowRealtime < runtime.timestamps.enableSettleUntilElapsed,
            onClearEnableSettleWindow = { runtime.timestamps.enableSettleUntilElapsed = 0L }
        )
        return tampered
    }

    fun sweepActiveWindowOnConnect() {
        try {
            val root = service.rootInActiveWindow ?: return
            val pkg = root.packageName?.toString() ?: ""

            // ── CRITICAL FIX: Never sweep Settings/Accessibility screens on reconnect ──
            // When Vivo force-unbinds our service (while the user is on Accessibility Settings)
            // and then rebinds us, rootInActiveWindow still points to the Accessibility Settings
            // screen. Sweeping it immediately calls processAccessibilityEvent() which fires
            // handleSecurityTamper() -> GLOBAL_ACTION_HOME -> Vivo watchdog unbinds us again.
            // This was the infinite disconnect loop.
            val isSettingsOrA11y = ClassNameMatchers.isSettingsOrA11yPackage(pkg)

            if (pkg.isBlank() ||
                pkg == service.packageName ||
                pkg.startsWith(BuildConfig.APPLICATION_ID) ||
                pkg.startsWith("com.blockall.blocker") ||
                isSettingsOrA11y
            ) {
                SafeNodeUtils.safeRecycle(root)
                Log.i(TAG, "sweepActiveWindowOnConnect: SKIPPED settings/a11y screen on reconnect (pkg=$pkg) -- avoids false tamper block")
                return
            }
            Log.i(TAG, "sweepActiveWindowOnConnect: active window snapshot pkg=$pkg")
            val dummyEvent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                AccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED).apply {
                    packageName = pkg
                    className = root.className?.toString() ?: ""
                }
            } else {
                @Suppress("DEPRECATION")
                AccessibilityEvent.obtain().apply {
                    eventType = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                    packageName = pkg
                    className = root.className?.toString() ?: ""
                }
            }
            runtime.router.process(dummyEvent)
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                @Suppress("DEPRECATION")
                dummyEvent.recycle()
            }
            SafeNodeUtils.safeRecycle(root)
        } catch (t: Throwable) {
            Log.w(TAG, "Error in sweepActiveWindowOnConnect", t)
        }
    }
}
