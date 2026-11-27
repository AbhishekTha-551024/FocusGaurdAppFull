package com.focusguard.app.service.utils

import com.focusguard.app.core.common.constants.Timings
import com.focusguard.app.overlay.manager.OverlayBlockType

/**
 * The one response FocusGuard is allowed to perform for a single intercepted tamper attempt.
 *
 * The distinction that matters is not "should we care" but "which action is safe right now":
 * Vivo's anti-tapjacking watchdog punishes `GLOBAL_ACTION_HOME` / `GLOBAL_ACTION_BACK` while its
 * security scan window is open, so a response that navigates would destroy the very service that
 * is trying to protect itself. Healing the secure setting and covering the screen with our own
 * Activity carries no such risk — an Activity start is not an accessibility global action.
 */
enum class TamperResponse {
    /** Haptic, HUD Toast, BACK then HOME, block overlay over Home. The normal full response. */
    FULL_RESPONSE,

    /**
     * Haptic and HUD Toast without performing a global accessibility navigation action
     * (BACK / HOME) while an OEM security scan window is open.
     */
    CONTEST_WITHOUT_NAVIGATING,

    /** Ignore the attempt entirely. Kept for non-self tamper classes inside an OEM scan window. */
    SILENT
}

/**
 * TamperResponsePolicy
 * ====================
 * Pure decision table separating "is this an attack on FocusGuard's own protection" from
 * "which response is safe right now", plus the pacing rule for the one response that no longer
 * navigates away. No android.* imports (AGENTS Rule 4) so the whole rule is
 * unit-testable without a device. Executed only by
 * [com.focusguard.app.service.handlers.TamperResponseHandler].
 */
object TamperResponsePolicy {

    /** Shield title used by every GUARD 4.1 accessibility self-protection intercept. */
    const val TARGET_ACCESSIBILITY_SETTINGS = "Accessibility Settings"

    /** Shield title used by GUARD 4.2 and the admin-loss paths. */
    const val TARGET_DEVICE_ADMINISTRATOR = "Device Administrator"

    /** Shield title used by the Hide Apps / Private Space path. */
    const val TARGET_HIDE_APPS_PROTECTION = "Hide Apps Protection"

    /**
     * True when the attempt targets FocusGuard's own Accessibility Service.
     *
     * This class is special because the OEM blanking that opens a scan window is triggered by the
     * user entering Settings — so "we are inside a scan window" and "the user is attacking the
     * accessibility toggle" are routinely the SAME moment. Suppressing that attempt means handing
     * the user the exact window in which the toggle can be flipped.
     */
    fun isSelfA11yProtectionTamper(targetName: String, blockType: OverlayBlockType): Boolean =
        targetName == TARGET_ACCESSIBILITY_SETTINGS &&
                blockType == OverlayBlockType.SETTINGS_TAMPER

    /**
     * Attempts that must never be swallowed by the scan window at all: they are the ones that
     * disable protection outright (Device Admin removal, uninstall, hidden-apps probing).
     */
    fun isExemptFromSuppression(
        targetName: String,
        blockType: OverlayBlockType,
        reason: String
    ): Boolean {
        return targetName == TARGET_DEVICE_ADMINISTRATOR ||
                targetName == TARGET_HIDE_APPS_PROTECTION ||
                blockType == OverlayBlockType.UNINSTALL_ATTEMPT ||
                blockType == OverlayBlockType.DEVICE_ADMIN_PROTECTION ||
                blockType == OverlayBlockType.ACCESSIBILITY_PROTECTION ||
                reason.contains("Device Admin", ignoreCase = true)
    }

    /**
     * The single decision every tamper response goes through.
     *
     * Outside a scan window, or for an exempt class, the historical full response runs unchanged.
     * Inside one, a self-accessibility attempt contests without global navigation actions.
     */
    fun decide(
        isOemScanWindowActive: Boolean,
        isExemptFromSuppression: Boolean,
        isSelfA11yProtection: Boolean
    ): TamperResponse {
        if (!isOemScanWindowActive || isExemptFromSuppression) return TamperResponse.FULL_RESPONSE
        return if (isSelfA11yProtection) TamperResponse.CONTEST_WITHOUT_NAVIGATING else TamperResponse.SILENT
    }

    /**
     * True when the visible self-accessibility contest may run again.
     */
    fun isSelfA11yContestDue(lastContestElapsed: Long, nowElapsed: Long): Boolean {
        if (lastContestElapsed <= 0L) return true
        if (nowElapsed < lastContestElapsed) return true
        return nowElapsed - lastContestElapsed >= Timings.SELF_A11Y_CONTEST_DEBOUNCE_MS
    }
}
