package com.focusguard.app.service.handlers

import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.focusguard.app.BuildConfig
import com.focusguard.app.domain.model.BlockReason
import com.focusguard.app.domain.model.TriggerAppInfo
import com.focusguard.app.domain.policy.UninstallAttemptDecision
import com.focusguard.app.domain.usecase.ShouldBlockUninstallAttemptUseCase
import com.focusguard.app.utils.LauncherDetector
import com.focusguard.app.utils.SafeNodeUtils
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "FG:Installer"
private const val PLAY_STORE_PACKAGE = "com.android.vending"

internal object PlayStoreUninstallPromptPolicy {
    private val CONFIRM_PHRASES = listOf(
        "uninstall this app",
        "do you want to uninstall",
        "uninstall focusguard",
        "are you sure you want to uninstall"
    )

    fun isFocusGuardUninstallPrompt(
        screenText: String,
        clickedText: String,
        isClickEvent: Boolean
    ): Boolean {
        val lowerScreen = screenText.lowercase()
        val lowerClicked = clickedText.lowercase()
        val targetsFocusGuard = SafeNodeUtils.hasText(lowerScreen, "focusguard", "com.focusguard.app") ||
            SafeNodeUtils.hasText(lowerClicked, "focusguard", "com.focusguard.app")
        if (!targetsFocusGuard) return false

        val hasConfirmPrompt = CONFIRM_PHRASES.any { lowerScreen.contains(it) }
        val clickedUninstall = isClickEvent && lowerClicked.contains("uninstall")
        return hasConfirmPrompt || clickedUninstall
    }
}

/**
 * PackageInstallerHandler
 * =======================
 * Dedicated handler for PackageInstaller uninstall screens.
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
        onTamperTriggered: (reason: BlockReason, customToastMessage: String?) -> Unit,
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

        val appInfo = TriggerAppInfo(pkg, "Package Installer")
        val eventText = e.text.joinToString(" ")
        val isFastFgTarget = eventText.contains("FocusGuard", ignoreCase = true) ||
                eventText.contains(BuildConfig.APPLICATION_ID, ignoreCase = true) ||
                eventText.contains("com.focusguard.app", ignoreCase = true)

        if (e.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && isFastFgTarget) {
            Log.w(TAG, "PREEMPTIVE BLOCK: Instant pre-render kill for PackageInstaller targeting FocusGuard ($pkg)")
            onTamperTriggered(
                BlockReason.UninstallProtection.UninstallDialog(sourceApp = appInfo),
                null
            )
            return true
        }

        if (rootNode != null && (isUninstallConfirmationForFocusGuard(rootNode) ||
                    SafeNodeUtils.containsKeywords(rootNode, "FocusGuard", BuildConfig.APPLICATION_ID, "com.focusguard.app"))) {
            onTamperTriggered(
                BlockReason.UninstallProtection.UninstallDialog(sourceApp = appInfo),
                null
            )
            return true
        }

        return false
    }

    fun processPlayStoreEvent(
        rootNode: AccessibilityNodeInfo?,
        e: AccessibilityEvent,
        pkg: String,
        isDeviceAdminActive: Boolean,
        onTamperTriggered: (reason: BlockReason, customToastMessage: String?) -> Unit
    ): Boolean {
        if (pkg != PLAY_STORE_PACKAGE) return false
        val policyCheck = shouldBlockUninstallAttemptUseCase(
            isDeviceAdminActive = isDeviceAdminActive,
            isAppInfoOrUninstallScreen = true
        )
        if (policyCheck !is UninstallAttemptDecision.Block) return false

        val screenText = SafeNodeUtils.extractScreenTextFast(rootNode)
        val clickedText = buildString {
            append(e.text.joinToString(" "))
            append(' ')
            append(e.contentDescription ?: "")
        }
        val isPrompt = PlayStoreUninstallPromptPolicy.isFocusGuardUninstallPrompt(
            screenText = screenText,
            clickedText = clickedText,
            isClickEvent = e.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED
        )
        if (!isPrompt) return false

        Log.w(TAG, "BLOCKING Play Store uninstall prompt targeting FocusGuard")
        onTamperTriggered(
            BlockReason.UninstallProtection.UninstallDialog(sourceApp = TriggerAppInfo(pkg, "Google Play Store")),
            null
        )
        return true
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

