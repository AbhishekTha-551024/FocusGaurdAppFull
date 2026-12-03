package com.focusguard.app.service.utils

import com.focusguard.app.core.common.constants.OemPackages
import com.focusguard.app.core.common.constants.Timings
import com.focusguard.app.domain.model.BlockReason

enum class TamperResponse {
    FULL_RESPONSE,
    CONTEST_WITHOUT_NAVIGATING,
    SILENT
}

enum class TamperCooldownDecision {
    PROCEED,
    SKIP_IN_FLIGHT,
    SKIP_COOLDOWN
}

/**
 * Pure decision table determining how FocusGuard responds to a tamper [BlockReason].
 * Executed only by [com.focusguard.app.service.handlers.TamperResponseHandler].
 */
object TamperResponsePolicy {

    fun isSelfA11yProtectionTamper(reason: BlockReason): Boolean =
        reason.isSelfAccessibilityProtection()

    fun isExemptFromSuppression(reason: BlockReason): Boolean =
        reason.isExemptFromOemScanSuppression()

    /** Identifies Settings subpage tamper categories eligible for Pop-before-Home + burst cooldown. */
    fun isSettingsTamperReason(reason: BlockReason): Boolean = when (reason) {
        is BlockReason.AccessibilityDisableAttempt,
        is BlockReason.DeviceAdminDeactivation,
        is BlockReason.SettingsTamper,
        is BlockReason.UninstallProtection.AppInfoScreen,
        is BlockReason.UninstallProtection.SettingsForceStopOrClearData -> true
        else -> false
    }

    /**
     * Settings guard screens pop one back-stack level first so reopening Settings lands on the list.
     * Excludes installer packages and `android` system window even when PackageClassifier
     * flags them as Settings-adjacent windows, so UninstallDialog / AntiCloner still exit immediately.
     */
    fun shouldPopBeforeHome(reason: BlockReason, pkg: String): Boolean {
        if (!isSettingsTamperReason(reason)) return false
        val lower = pkg.trim().lowercase()
        if (lower == OemPackages.ANDROID || PackageClassifier.isInstallerPackage(lower, "")) return false
        return PackageClassifier.isSettingsPackage(lower)
    }

    /** Enforces an in-flight lock and bounded cooldown across rapid window/content bursts. */
    fun evaluateTamperEntry(
        isInFlight: Boolean,
        lastTamperElapsed: Long,
        nowElapsed: Long,
        cooldownMs: Long = Timings.SETTINGS_TAMPER_COOLDOWN_MS
    ): TamperCooldownDecision {
        if (isInFlight) return TamperCooldownDecision.SKIP_IN_FLIGHT
        if (lastTamperElapsed >= 0L && nowElapsed >= lastTamperElapsed) {
            if (nowElapsed - lastTamperElapsed < cooldownMs) {
                return TamperCooldownDecision.SKIP_COOLDOWN
            }
        }
        return TamperCooldownDecision.PROCEED
    }

    fun decide(
        isOemScanWindowActive: Boolean,
        isExemptFromSuppression: Boolean,
        isSelfA11yProtection: Boolean
    ): TamperResponse {
        if (!isOemScanWindowActive || isExemptFromSuppression) return TamperResponse.FULL_RESPONSE
        return if (isSelfA11yProtection) TamperResponse.CONTEST_WITHOUT_NAVIGATING else TamperResponse.SILENT
    }

    fun isSelfA11yContestDue(lastContestElapsed: Long, nowElapsed: Long): Boolean {
        if (lastContestElapsed <= 0L) return true
        if (nowElapsed < lastContestElapsed) return true
        return nowElapsed - lastContestElapsed >= Timings.SELF_A11Y_CONTEST_DEBOUNCE_MS
    }
}
