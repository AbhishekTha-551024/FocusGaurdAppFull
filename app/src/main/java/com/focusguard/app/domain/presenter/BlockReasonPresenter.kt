package com.focusguard.app.domain.presenter

import com.focusguard.app.domain.model.BlockOverlayModel
import com.focusguard.app.domain.model.BlockReason
import com.focusguard.app.domain.model.OverlayAppearance
import java.time.Clock
import java.util.Locale

/**
 * Pure Kotlin presenter mapping any strongly-typed [BlockReason] to a localized [BlockOverlayModel].
 * Zero `android.*` imports; time and duration formatting uses the injected [clock] and [Locale].
 */
class BlockReasonPresenter(
    private val clock: Clock = Clock.systemDefaultZone()
) {
    private val detail = BlockReasonDetailBuilder(clock)

    fun present(
        reason: BlockReason,
        showExactMatchedWord: Boolean = false,
        locale: Locale = Locale.getDefault(),
        appearance: OverlayAppearance = OverlayAppearance()
    ): BlockOverlayModel {
        val base = when (reason) {
            is BlockReason.UninstallProtection -> ProtectionBlockPresenter.presentUninstall(reason, detail)
            is BlockReason.DeviceAdminDeactivation -> ProtectionBlockPresenter.presentDeviceAdmin(reason, detail)
            is BlockReason.AccessibilityDisableAttempt -> ProtectionBlockPresenter.presentAccessibility(reason, detail)
            is BlockReason.SettingsTamper -> ProtectionBlockPresenter.presentSettingsTamper(reason, detail)
            is BlockReason.AntiCloner -> ProtectionBlockPresenter.presentAntiCloner(reason, detail)
            is BlockReason.KeywordDetected -> ContentBlockPresenter.presentKeyword(reason, showExactMatchedWord, detail)
            is BlockReason.AdultSite -> ContentBlockPresenter.presentAdultSite(reason, showExactMatchedWord, detail)
            is BlockReason.UnsupportedBrowser -> ContentBlockPresenter.presentUnsupportedBrowser(reason, detail)
            is BlockReason.IncognitoBlocked -> ContentBlockPresenter.presentIncognito(reason, detail)
            is BlockReason.ReelsOrShortsBlocked -> ContentBlockPresenter.presentReelsOrShorts(reason, detail)
            is BlockReason.HardBlockedApp -> LimitBlockPresenter.presentHardBlockedApp(reason, detail)
            is BlockReason.TimeLimitReached -> LimitBlockPresenter.presentTimeLimit(reason, locale, detail)
            is BlockReason.ScheduleBlock -> LimitBlockPresenter.presentSchedule(reason, locale, detail)
            is BlockReason.DeepFocusOrLockdown -> LimitBlockPresenter.presentDeepFocus(reason, detail)
            is BlockReason.MindfulPause -> LimitBlockPresenter.presentMindfulPause(reason, detail)
            is BlockReason.MindfulAllowanceEnded -> LimitBlockPresenter.presentMindfulEnded(reason, detail)
            is BlockReason.NewAppInstallBlock -> LimitBlockPresenter.presentNewAppInstall(reason, detail)
            BlockReason.OverlayPreview -> LimitBlockPresenter.presentPreview(detail)
        }
        return base.copy(appearance = appearance)
    }
}
