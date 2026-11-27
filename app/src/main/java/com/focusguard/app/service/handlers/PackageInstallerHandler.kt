package com.focusguard.app.service.handlers

import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.focusguard.app.domain.policy.UninstallAttemptDecision
import com.focusguard.app.domain.usecase.ShouldBlockUninstallAttemptUseCase
import com.focusguard.app.utils.LauncherDetector
import com.focusguard.app.utils.SafeNodeUtils
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "FG:Installer"

/**
 * PackageInstallerHandler
 * =======================
 * Dedicated handler for PackageInstaller & Google Play Store uninstall screens.
 * - Detects uninstall confirmation dialogs across Android versions and OEM skins.
 * - Confirms whether FocusGuard specifically is the target of the uninstall dialog.
 * - Evaluates [ShouldBlockUninstallAttemptUseCase] before blocking.
 */
@Singleton
class PackageInstallerHandler @Inject constructor(
    private val launcherDetector: LauncherDetector,
    private val shouldBlockUninstallAttemptUseCase: ShouldBlockUninstallAttemptUseCase
) {

    /**
     * Evaluates package installer events.
     * @return true if intercepted/handled, false if allowed.
     */
    fun processInstallerEvent(
        rootNode: AccessibilityNodeInfo?,
        e: AccessibilityEvent,
        pkg: String,
        className: String,
        protectionWanted: Boolean,
        onTamperTriggered: (sourcePkg: String, reason: String, targetName: String, customToastMessage: String) -> Unit,
        isDeviceAdminActive: Boolean = protectionWanted
    ): Boolean {
        val policyCheck = shouldBlockUninstallAttemptUseCase(
            isDeviceAdminActive = isDeviceAdminActive,
            isAppInfoOrUninstallScreen = true
        )
        if (policyCheck !is UninstallAttemptDecision.Block) {
            Log.i(TAG, "Uninstall allowed: Uninstall Protection is OFF or expired.")
            return false
        }

        val isPlayStore = pkg == "com.android.vending"
        val eventText = e.text.joinToString(" ")
        val isFastFgTarget = eventText.contains("FocusGuard", ignoreCase = true) ||
                eventText.contains("com.focusguard.app", ignoreCase = true)

        if (e.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && isFastFgTarget) {
            Log.w(TAG, "PREEMPTIVE BLOCK: Instant pre-render kill for PackageInstaller targeting FocusGuard ($pkg)")
            onTamperTriggered(
                pkg,
                if (isPlayStore) "Google Play Store Uninstall Targeting FocusGuard" else "Package Installer Targeting FocusGuard",
                "FocusGuard Uninstall",
                "🚫 Uninstalling FocusGuard is protected. Complete the friction challenge in the app."
            )
            return true
        }

        if (rootNode != null && (isUninstallConfirmationForFocusGuard(rootNode) ||
                    SafeNodeUtils.containsKeywords(rootNode, "FocusGuard", "com.focusguard.app"))) {
            onTamperTriggered(
                pkg,
                if (isPlayStore) "Google Play Store Uninstall Targeting FocusGuard" else "Package Installer Targeting FocusGuard",
                "FocusGuard Uninstall",
                "🚫 Uninstalling FocusGuard is protected. Complete the friction challenge in the app."
            )
            return true
        }

        return false
    }

    /**
     * Confirms whether the active dialog is an uninstall confirmation dialog targeting FocusGuard.
     * Works natively across all Android versions and OEM skins (Vivo, Samsung, Xiaomi, Pixel, etc.).
     */
    fun isUninstallConfirmationForFocusGuard(rootNode: AccessibilityNodeInfo?): Boolean {
        if (rootNode == null) return false

        // Must have Accessibility screen excluded first so accessibility prompts are never flagged
        val fullText = SafeNodeUtils.extractScreenTextFast(rootNode)
        val isA11yScreen = SafeNodeUtils.hasText(
            fullText,
            "accessibility",
            "screen protection",
            "use focusguard",
            "turn on focusguard",
            "allow focusguard",
            "installed apps",
            "downloaded apps",
            "full control of your device"
        )
        if (isA11yScreen) {
            return false
        }

        return SafeNodeUtils.matchesUninstallDialog(
            findNodesByViewId = { viewId -> SafeNodeUtils.queryNodeTextPairs(rootNode, viewId) },
            fullScreenText = fullText
        )
    }
}

