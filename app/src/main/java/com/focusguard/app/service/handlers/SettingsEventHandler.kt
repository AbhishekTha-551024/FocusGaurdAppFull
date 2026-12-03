package com.focusguard.app.service.handlers

import android.accessibilityservice.AccessibilityService
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.focusguard.app.R
import com.focusguard.app.core.common.constants.Timings
import com.focusguard.app.domain.model.AccessibilityTamperSurface
import com.focusguard.app.domain.model.AppInfoDestructiveAction
import com.focusguard.app.domain.model.BlockReason
import com.focusguard.app.domain.model.ForceStopOrClearAction
import com.focusguard.app.domain.model.TriggerAppInfo
import com.focusguard.app.domain.policy.AccessibilityDisableDecision
import com.focusguard.app.domain.policy.AccessibilityDisablePolicy
import com.focusguard.app.domain.policy.DeviceAdminDeactivationDecision
import com.focusguard.app.domain.policy.UninstallAttemptDecision
import com.focusguard.app.domain.usecase.ShouldBlockAccessibilityDetailAccessUseCase
import com.focusguard.app.domain.usecase.ShouldBlockDeviceAdminDeactivationUseCase
import com.focusguard.app.domain.usecase.ShouldBlockUninstallAttemptUseCase
import com.focusguard.app.service.FocusGuardAccessibilityService
import com.focusguard.app.service.utils.AccessibilityNodeSnapshotBuilder
import com.focusguard.app.service.utils.AccessibilityServiceScreenMatcher
import com.focusguard.app.service.utils.DeviceAdminScreenMatcher
import com.focusguard.app.service.utils.TamperResponsePolicy
import com.focusguard.app.utils.AccessibilityStatusChecker
import com.focusguard.app.utils.SafeNodeUtils
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "FG:Settings"

/**
 * SettingsEventHandler
 * ====================
 * Specialized handler for Android System Settings & OEM Security Centers.
 * - Detects tampering with Accessibility Services and Device Administration.
 * - Inspects Force Stop, Clear Storage, and Uninstall buttons specifically on FocusGuard's details page.
 * - Filters out false-positive Vivo SubSettings and general settings navigation.
 * - Enforces OEM Dual Apps and Hide Apps restrictions when shields are active.
 */
@Singleton
class SettingsEventHandler @Inject constructor(
    private val featureGuardHandler: SettingsFeatureGuardHandler,
    private val dateTimeGuardHandler: DateTimeSettingsGuardHandler,
    private val batteryGuardHandler: BatteryRestrictionGuardHandler,
    private val shouldBlockUninstallAttemptUseCase: ShouldBlockUninstallAttemptUseCase,
    private val shouldBlockDeviceAdminDeactivationUseCase: ShouldBlockDeviceAdminDeactivationUseCase,
    private val shouldBlockAccessibilityDetailAccessUseCase: ShouldBlockAccessibilityDetailAccessUseCase
) {
    private var lastSettingsContentScanTimestamp: Long = 0L
    private var lastSelfA11yContestTimestamp: Long = 0L
    private var lastEarlyA11yDetailBlockTimestamp: Long = 0L
    private var lastDeviceAdminBlockTimestamp: Long = 0L
    private var lastAppInfoBlockTimestamp: Long = 0L

    fun isFocusGuardAppDetailsPage(rootNode: AccessibilityNodeInfo?): Boolean =
        SafeNodeUtils.isFocusGuardAppDetailsPage(rootNode)

    fun processSettingsEvent(
        service: AccessibilityService,
        rootNode: AccessibilityNodeInfo?,
        e: AccessibilityEvent?,
        pkg: String,
        className: String,
        protectionWanted: Boolean,
        isDeviceAdminCurrentlyActive: Boolean,
        nowRealtime: Long,
        getCachedAppLabel: (String) -> String,
        onHandleSecurityTamper: (reason: BlockReason, customToastMessage: String?) -> Unit,
        isOnboardingComplete: Boolean = true,
        isWithinEnableSettleWindow: Boolean = false,
        onClearEnableSettleWindow: () -> Unit = {}
    ): Boolean {
        val eventType = e?.eventType ?: AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        if (e != null && eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            if (nowRealtime - lastSettingsContentScanTimestamp < 150L) return true
            lastSettingsContentScanTimestamp = nowRealtime
        }
        val isWithinAdminActivationWindow = !isDeviceAdminCurrentlyActive && (nowRealtime < FocusGuardAccessibilityService.adminActivationAllowedUntil)
        if (className.contains("DeviceAdminAdd", ignoreCase = true) && isWithinAdminActivationWindow) {
            return true
        }
        val clickedControl = e?.let { extractClickedControl(it) } ?: ClickedSettingsControl("", false)
        val screenText = SafeNodeUtils.extractScreenTextFast(rootNode)
        val clickedAction = SettingsTamperPolicy.classifyClickedAction(
            isClick = eventType == AccessibilityEvent.TYPE_VIEW_CLICKED,
            clickedText = clickedControl.text,
            checkedToggleClicked = clickedControl.checkedToggle
        )

        // ── GUARD 4.0: EARLY ACCESSIBILITY SERVICE DETAIL SCREEN BLOCK ──
        val screenSnapshot = AccessibilityNodeSnapshotBuilder.build(
            rootNode = rootNode,
            packageName = pkg,
            className = className,
            fullScreenText = screenText,
            isSearchScreenResolver = { hasFocusedSearch ->
                SettingsTamperPolicy.isSettingsSearchScreen(className, hasFocusedSearch)
            }
        )
        val serviceLabels = listOf(
            service.getString(R.string.accessibility_service_label),
            "FocusGuard Screen Protection",
            "FocusGuard",
            "फोकसगार्ड",
            SafeNodeUtils.FOCUSGUARD_PACKAGE_ID
        )
        val isFocusGuardA11yDetail = AccessibilityServiceScreenMatcher.isFocusGuardServiceDetailScreen(
            snapshot = screenSnapshot,
            serviceLabels = serviceLabels
        )
        if (isWithinEnableSettleWindow &&
            AccessibilityServiceScreenMatcher.isExplicitNonDetailSettingsScreen(screenSnapshot, serviceLabels)
        ) {
            onClearEnableSettleWindow()
        }
        val isFocusGuardA11yEnabled = AccessibilityStatusChecker.isAccessibilityConfiguredInSettings(service)
        val isAuthorizedTeardownNow = nowRealtime < FocusGuardAccessibilityService.authorizedAdminTeardownUntil
        val isWithinGrace = !isOnboardingComplete || (nowRealtime < FocusGuardAccessibilityService.adminActivationAllowedUntil)
        val earlyA11yDecision = shouldBlockAccessibilityDetailAccessUseCase(
            isFocusGuardAccessibilityEnabled = isFocusGuardA11yEnabled,
            isFocusGuardServiceDetailScreen = isFocusGuardA11yDetail,
            isAuthorizedTeardown = isAuthorizedTeardownNow,
            isWithinOnboardingOrActivationGrace = isWithinGrace,
            isWithinEnableSettleWindow = isWithinEnableSettleWindow
        )
        if (earlyA11yDecision is AccessibilityDisableDecision.Block) {
            if (AccessibilityDisablePolicy.isDetailBlockDue(lastEarlyA11yDetailBlockTimestamp, nowRealtime)) {
                lastEarlyA11yDetailBlockTimestamp = nowRealtime
                Log.w(TAG, "BLOCKING FocusGuard Accessibility detail screen early! (cls: $className, event: $eventType)")
                onHandleSecurityTamper(
                    BlockReason.AccessibilityDisableAttempt(
                        sourceApp = TriggerAppInfo(pkg, getCachedAppLabel(pkg)),
                        surface = AccessibilityTamperSurface.DETAIL_PAGE
                    ),
                    service.getString(R.string.accessibility_protection_toast)
                )
            }
            return true
        }

        // ── GUARD 4.1: ACCESSIBILITY SETTINGS DEACTIVATION TAMPER (backup click guard) ──
        if (protectionWanted) {
            val isA11y = className.contains("Accessibility", ignoreCase = true) ||
                    SafeNodeUtils.hasText(screenText, "accessibility", "screen protection", "सुलभता", "accesibilidad", "accessibilité", "bedienungshilfen")
            val targetsFocusGuardInA11y = SafeNodeUtils.containsTargetText(screenText)
            if (SettingsTamperPolicy.shouldBlockAccessibilityDisable(
                    isAccessibilityScreen = isA11y,
                    targetsFocusGuard = targetsFocusGuardInA11y,
                    action = clickedAction
                )
            ) {
                Log.w(TAG, "BLOCKING FocusGuard Accessibility disable action (cls: $className)")
                contestSelfA11yTamper(
                    nowRealtime = nowRealtime,
                    pkg = pkg,
                    appLabel = getCachedAppLabel(pkg),
                    customToastMessage = service.getString(R.string.toast_a11y_protected),
                    onHandleSecurityTamper = onHandleSecurityTamper
                )
                return true
            }
        }

        // ── GUARD 4.2: DEVICE ADMIN DEACTIVATION TAMPER ──
        val targetsFocusGuardInAdmin = SafeNodeUtils.containsTargetText(screenText)
        val isFocusGuardAdminDetail = DeviceAdminScreenMatcher.isFocusGuardDeviceAdminDetailScreen(
            className = className,
            screenText = screenText,
            targetsFocusGuard = targetsFocusGuardInAdmin,
            isDeviceAdminActive = isDeviceAdminCurrentlyActive,
            clickedDeactivateAction = clickedAction == SettingsDestructiveAction.DISABLE
        )
        val isAuthorizedAdminTeardown = nowRealtime < FocusGuardAccessibilityService.authorizedAdminTeardownUntil
        val adminDecision = shouldBlockDeviceAdminDeactivationUseCase(
            isDeviceAdminActive = isDeviceAdminCurrentlyActive,
            isWithinActivationGraceWindow = nowRealtime < FocusGuardAccessibilityService.adminActivationAllowedUntil,
            isAuthorizedTeardown = isAuthorizedAdminTeardown,
            isFocusGuardDeviceAdminDetailScreen = isFocusGuardAdminDetail
        )
        if (adminDecision is DeviceAdminDeactivationDecision.Block) {
            if (nowRealtime - lastDeviceAdminBlockTimestamp >= Timings.TRANSITION_DEBOUNCE_MS) {
                lastDeviceAdminBlockTimestamp = nowRealtime
                Log.w(TAG, "BLOCKING FocusGuard Device Admin detail screen! (cls: $className, event: $eventType)")
                onHandleSecurityTamper(
                    BlockReason.DeviceAdminDeactivation(
                        sourceApp = TriggerAppInfo(pkg, getCachedAppLabel(pkg)),
                        deactivateClicked = clickedAction == SettingsDestructiveAction.DISABLE
                    ),
                    service.getString(R.string.device_admin_protection_toast)
                )
            }
            return true
        }

        // ── GUARD 4.3: APP INFO / FORCE STOP / CLEAR STORAGE TAMPER ──
        val isSpecificallyFocusGuardApp = isFocusGuardAppDetailsPage(rootNode)
        val appInfoDecision = shouldBlockUninstallAttemptUseCase(
            isDeviceAdminActive = isDeviceAdminCurrentlyActive,
            isAppInfoOrUninstallScreen = isSpecificallyFocusGuardApp
        )
        if (appInfoDecision is UninstallAttemptDecision.Block) {
            if (SettingsTamperPolicy.shouldBlockFocusGuardAppAction(
                    isFocusGuardAppDetailsPage = true,
                    action = clickedAction
                )
            ) {
                if (nowRealtime - lastAppInfoBlockTimestamp >= Timings.TRANSITION_DEBOUNCE_MS) {
                    lastAppInfoBlockTimestamp = nowRealtime
                    Log.w(TAG, "BLOCKING destructive action ($clickedAction) on FocusGuard App Info page")
                    val appInfo = TriggerAppInfo(pkg, getCachedAppLabel(pkg))
                    val blockReason = when (clickedAction) {
                        SettingsDestructiveAction.FORCE_STOP -> BlockReason.UninstallProtection.SettingsForceStopOrClearData(appInfo, ForceStopOrClearAction.FORCE_STOP)
                        SettingsDestructiveAction.CLEAR_DATA -> BlockReason.UninstallProtection.SettingsForceStopOrClearData(appInfo, ForceStopOrClearAction.CLEAR_DATA)
                        SettingsDestructiveAction.DISABLE -> BlockReason.UninstallProtection.AppInfoScreen(appInfo, AppInfoDestructiveAction.DISABLE)
                        else -> BlockReason.UninstallProtection.AppInfoScreen(appInfo, AppInfoDestructiveAction.UNINSTALL)
                    }
                    onHandleSecurityTamper(blockReason, service.getString(R.string.toast_app_info_protected))
                } else {
                    Log.d(TAG, "App Info destructive block debounced while Settings transitions")
                }
                return true
            }
        }

        if (batteryGuardHandler.process(
                service, eventType, screenSnapshot, clickedControl.text, pkg, className,
                isAuthorizedTeardownNow, isWithinGrace, nowRealtime, getCachedAppLabel, onHandleSecurityTamper
            )
        ) return true

        if (dateTimeGuardHandler.process(
                service, screenSnapshot, pkg, className, isAuthorizedTeardownNow, nowRealtime, getCachedAppLabel, onHandleSecurityTamper
            )
        ) return true

        if (featureGuardHandler.process(rootNode, pkg, className, protectionWanted, getCachedAppLabel, onHandleSecurityTamper)) {
            return true
        }

        return true
    }

    private fun extractClickedControl(event: AccessibilityEvent): ClickedSettingsControl {
        if (event.eventType != AccessibilityEvent.TYPE_VIEW_CLICKED) return ClickedSettingsControl("", false)
        val source = try {
            event.source
        } catch (_: Exception) {
            null
        }
        val text = buildString {
            append(event.text.joinToString(" "))
            append(' ')
            append(event.contentDescription ?: "")
            append(' ')
            append(source?.text ?: "")
            append(' ')
            append(source?.contentDescription ?: "")
            append(' ')
            append(source?.viewIdResourceName ?: "")
        }
        val isCheckedToggle = source?.let { it.isCheckable && it.isChecked } == true
        SafeNodeUtils.safeRecycle(source)
        return ClickedSettingsControl(text, isCheckedToggle)
    }

    /**
     * Runs the visible contest against an attempt on FocusGuard's own Accessibility Service, paced
     * by [TamperResponsePolicy.isSelfA11yContestDue].
     *
     * Pacing avoids repeated toasts/haptics when an OEM scan window keeps the user on the
     * Accessibility details screen while window-content events stream in.
     */
    private fun contestSelfA11yTamper(
        nowRealtime: Long,
        pkg: String,
        appLabel: String,
        customToastMessage: String,
        onHandleSecurityTamper: (reason: BlockReason, customToastMessage: String?) -> Unit
    ) {
        if (!TamperResponsePolicy.isSelfA11yContestDue(lastSelfA11yContestTimestamp, nowRealtime)) {
            Log.d(TAG, "Self-a11y contest paced out for a repeat attempt")
            return
        }
        lastSelfA11yContestTimestamp = nowRealtime
        onHandleSecurityTamper(
            BlockReason.AccessibilityDisableAttempt(
                sourceApp = TriggerAppInfo(pkg, appLabel),
                surface = AccessibilityTamperSurface.TOGGLE_CLICK
            ),
            customToastMessage
        )
    }
}

private data class ClickedSettingsControl(
    val text: String,
    val checkedToggle: Boolean
)
