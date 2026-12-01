package com.focusguard.app.domain.presenter

import com.focusguard.app.R
import com.focusguard.app.domain.model.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

class BlockReasonPresenterTest {

    private val fixedClock: Clock = Clock.fixed(
        Instant.parse("2026-11-27T10:15:00Z"),
        ZoneId.of("UTC")
    )
    private val presenter = BlockReasonPresenter(clock = fixedClock)
    private val chrome = TriggerAppInfo("com.android.chrome", "Chrome")
    private val launcher = TriggerAppInfo("com.android.launcher3", "Launcher")
    private val settings = TriggerAppInfo("com.android.settings", "Settings")
    private val facebook = TriggerAppInfo("com.facebook.katana", "Facebook")

    @Test
    fun everyBlockReasonVariantProducesValidLocalizedModel() {
        val variants: List<BlockReason> = listOf(
            BlockReason.UninstallProtection.LauncherLongPressPopup(launcher, LauncherPopupAction.LONG_PRESS_MENU),
            BlockReason.UninstallProtection.LauncherLongPressPopup(launcher, LauncherPopupAction.UNINSTALL_SHORTCUT),
            BlockReason.UninstallProtection.LauncherLongPressPopup(launcher, LauncherPopupAction.CLONE_SHORTCUT),
            BlockReason.UninstallProtection.LauncherDragUninstall(launcher),
            BlockReason.UninstallProtection.AppInfoScreen(settings, AppInfoDestructiveAction.UNINSTALL),
            BlockReason.UninstallProtection.AppInfoScreen(settings, AppInfoDestructiveAction.DISABLE),
            BlockReason.UninstallProtection.UninstallDialog(TriggerAppInfo("com.android.vending", "Play Store"), isPlayStore = true),
            BlockReason.UninstallProtection.UninstallDialog(TriggerAppInfo("com.google.android.packageinstaller", "Installer"), isPlayStore = false),
            BlockReason.UninstallProtection.SettingsForceStopOrClearData(settings, ForceStopOrClearAction.FORCE_STOP),
            BlockReason.UninstallProtection.SettingsForceStopOrClearData(settings, ForceStopOrClearAction.CLEAR_DATA),
            BlockReason.DeviceAdminDeactivation(settings, deactivateClicked = false),
            BlockReason.DeviceAdminDeactivation(settings, deactivateClicked = true),
            BlockReason.AccessibilityDisableAttempt(settings, AccessibilityTamperSurface.DETAIL_PAGE),
            BlockReason.AccessibilityDisableAttempt(settings, AccessibilityTamperSurface.TOGGLE_CLICK),
            BlockReason.SettingsTamper.HideAppsBlocked(settings, inSystemSettings = true),
            BlockReason.SettingsTamper.HideAppsBlocked(launcher, inSystemSettings = false),
            BlockReason.SettingsTamper.ClockTamperDetected(settings),
            BlockReason.SettingsTamper.DateTimeSettingsBlocked(settings),
            BlockReason.KeywordDetected(MatchSurface.SEARCH_FIELD, chrome, KeywordMatchSource.USER_KEYWORD, "distraction"),
            BlockReason.KeywordDetected(MatchSurface.PAGE_TEXT, chrome, KeywordMatchSource.BUILT_IN_ADULT_PROFILE, "sampleterm", "RULE_TOKEN"),
            BlockReason.AdultSite(MatchSurface.URL_BAR, chrome, AdultSiteCategory.ADULT_DOMAIN, "site.invalid"),
            BlockReason.UnsupportedBrowser(TriggerAppInfo("com.xsafe.browser", "XBrowser"), "Chrome, Brave"),
            BlockReason.IncognitoBlocked(chrome),
            BlockReason.ReelsOrShortsBlocked(facebook, ShortVideoPlatform.FACEBOOK_REELS, ShortVideoSurface.REELS_TAB),
            BlockReason.HardBlockedApp(chrome, inSplitScreen = false),
            BlockReason.HardBlockedApp(chrome, inSplitScreen = true),
            BlockReason.TimeLimitReached(chrome, limitMinutes = 30, usedMinutes = 30, resetsAtEpochMs = 0L),
            BlockReason.ScheduleBlock(chrome, scheduleName = "Work Hours", endsAtHour24 = 17, endsAtMinute = 30),
            BlockReason.DeepFocusOrLockdown(chrome, remainingMillis = 4_200_000L, allowedAppsHint = "Calls & 2 apps"),
            BlockReason.MindfulPause(chrome),
            BlockReason.MindfulAllowanceEnded(chrome, allowanceMinutes = 5),
            BlockReason.AntiCloner(settings, ClonerDetectionSource.SETTINGS_DUAL_APPS),
            BlockReason.NewAppInstallBlock(TriggerAppInfo("com.new.app", "NewApp")),
            BlockReason.OverlayPreview
        )

        variants.forEach { reason ->
            val model = presenter.present(reason, showExactMatchedWord = false, locale = Locale.US)
            assertNotEquals("category resId for $reason", 0, model.categoryLabel.resId)
            assertNotEquals("title resId for $reason", 0, model.title.resId)
            assertNotEquals("summary resId for $reason", 0, model.summary.resId)
            assertTrue("detailLines non-empty for $reason", model.detailLines.size >= 3)
        }
    }

    @Test
    fun maskingHidesBuiltInTermWhenShowExactFalse_andRevealsWhenTrue() {
        val secretTerm = "sample_adult_token_secret"
        val adultReason = BlockReason.KeywordDetected(
            surface = MatchSurface.SEARCH_FIELD,
            sourceApp = chrome,
            matchSource = KeywordMatchSource.BUILT_IN_ADULT_PROFILE,
            matchedDisplay = secretTerm,
            ruleCode = "RULE_TOKEN"
        )

        val maskedModel = presenter.present(adultReason, showExactMatchedWord = false, locale = Locale.US)
        assertFalse(maskedModel.summary.args.any { it.toString().contains(secretTerm) })
        assertEquals(listOf("Chrome", "s********"), maskedModel.summary.args)
        assertEquals(R.string.block_summary_adult_keyword_with_term, maskedModel.summary.resId)

        val exactModel = presenter.present(adultReason, showExactMatchedWord = true, locale = Locale.US)
        assertEquals(listOf("Chrome", secretTerm), exactModel.summary.args)

        // Domain masking checks
        val siteReason = BlockReason.AdultSite(
            surface = MatchSurface.URL_BAR,
            sourceApp = chrome,
            category = AdultSiteCategory.DEBUG_TEST_DOMAIN,
            matchedHostDisplay = "fg-test-blocked-domain.invalid"
        )
        val maskedSite = presenter.present(siteReason, showExactMatchedWord = false)
        assertEquals(listOf("Chrome", "f***.invalid"), maskedSite.summary.args)
        val exactSite = presenter.present(siteReason, showExactMatchedWord = true)
        assertEquals(listOf("Chrome", "fg-test-blocked-domain.invalid"), exactSite.summary.args)
    }

    @Test
    fun userKeywordAlwaysShowsExactKeyword_butSafeAuditSummaryNeverLeaksAnyText() {
        val secretUserKeyword = "SUPER_SECRET_USER_KW_42"
        val userReason = BlockReason.KeywordDetected(
            surface = MatchSurface.URL_BAR,
            sourceApp = chrome,
            matchSource = KeywordMatchSource.USER_KEYWORD,
            matchedDisplay = secretUserKeyword
        )

        val model = presenter.present(userReason, showExactMatchedWord = false)
        assertEquals(R.string.block_summary_keyword_user, model.summary.resId)
        assertEquals(listOf(secretUserKeyword, "Chrome"), model.summary.args)

        val audit = userReason.safeAuditSummary()
        assertFalse("safeAuditSummary leaked user keyword: $audit", audit.contains(secretUserKeyword))

        val secretBuiltIn = "SECRET_ADULT_TOKEN_99"
        val builtInReason = BlockReason.KeywordDetected(
            surface = MatchSurface.PAGE_TEXT,
            sourceApp = chrome,
            matchSource = KeywordMatchSource.BUILT_IN_ADULT_PROFILE,
            matchedDisplay = secretBuiltIn,
            ruleCode = "RULE_TOKEN"
        )
        assertFalse(builtInReason.safeAuditSummary().contains(secretBuiltIn))
        assertFalse(
            presenter.present(builtInReason, showExactMatchedWord = false).toString().contains(secretBuiltIn)
        )
    }

    @Test
    fun timeAndDurationFormattingUsesInjectedClockAndLocale() {
        val schedule = BlockReason.ScheduleBlock(chrome, "Deep Work", endsAtHour24 = 17, endsAtMinute = 30)
        val usModel = presenter.present(schedule, locale = Locale.US)
        val ukModel = presenter.present(schedule, locale = Locale.UK)
        assertTrue(usModel.summary.args.last().toString().contains("5:30"))
        assertTrue(ukModel.summary.args.last().toString().contains("17:30"))

        val timeLimit = BlockReason.TimeLimitReached(chrome, limitMinutes = 25, usedMinutes = 25, resetsAtEpochMs = 0L)
        val limitModel = presenter.present(timeLimit, locale = Locale.UK)
        val resetLine = limitModel.detailLines.first { it.label.resId == R.string.block_detail_label_resets_at }
        assertEquals("00:00", resetLine.value.args.first().toString())

        val deepFocus = BlockReason.DeepFocusOrLockdown(chrome, remainingMillis = (1 * 3600 + 15 * 60) * 1000L)
        val dfModel = presenter.present(deepFocus, locale = Locale.US)
        val durationLine = dfModel.detailLines.first { it.label.resId == R.string.block_detail_label_time_left }
        assertEquals(R.string.block_duration_hours_minutes, durationLine.value.resId)
        assertEquals(listOf(1L, 15L), durationLine.value.args)
    }

    @Test
    fun overlayAppearanceCombinationsArePreservedAndTalkBackRemainsIntactWhenAllOff() {
        val reason = BlockReason.HardBlockedApp(chrome)

        val allOn = presenter.present(
            reason,
            appearance = OverlayAppearance(
                showMessage = true,
                showDetails = true,
                customMessage = "Stay strong",
                wallpaperPath = "/data/user/0/overlay.jpg",
                dimAlpha = 0.7f
            )
        )
        assertTrue(allOn.appearance.showMessage)
        assertTrue(allOn.appearance.showDetails)
        assertEquals("Stay strong", allOn.appearance.sanitizedCustomMessage())
        assertTrue(allOn.appearance.hasCustomWallpaper)
        assertFalse(allOn.appearance.isMinimalMode)

        val msgOffDetailsOn = presenter.present(
            reason,
            appearance = OverlayAppearance(showMessage = false, showDetails = true)
        )
        assertFalse(msgOffDetailsOn.appearance.showMessage)
        assertTrue(msgOffDetailsOn.appearance.showDetails)
        assertFalse(msgOffDetailsOn.appearance.isMinimalMode)

        val msgOnDetailsOff = presenter.present(
            reason,
            appearance = OverlayAppearance(showMessage = true, showDetails = false)
        )
        assertTrue(msgOnDetailsOff.appearance.showMessage)
        assertFalse(msgOnDetailsOff.appearance.showDetails)

        val allOff = presenter.present(
            reason,
            appearance = OverlayAppearance(
                showMessage = false,
                showDetails = false,
                customMessage = "   ",
                wallpaperPath = null
            )
        )
        assertTrue(allOff.appearance.isMinimalMode)
        // TalkBack relies on title and summary remaining populated in the model even when visually hidden
        assertNotEquals(0, allOff.title.resId)
        assertNotEquals(0, allOff.summary.resId)
    }

    @Test
    fun deepFocusDismissNeverNavigatesHome() {
        val deepFocus = BlockReason.DeepFocusOrLockdown(
            sourceApp = chrome,
            remainingMillis = 60_000L
        )
        assertFalse(deepFocus.shouldSendHomeOnOverlayDismiss(requested = true, wasHeld = true))
        assertTrue(
            BlockReason.HardBlockedApp(chrome)
                .shouldSendHomeOnOverlayDismiss(requested = false, wasHeld = true)
        )
    }

    @Test
    fun dateTimeSettingsBlockedIsExemptFromOemScanSuppression() {
        val reason = BlockReason.SettingsTamper.DateTimeSettingsBlocked(settings)
        assertTrue(reason.isExemptFromOemScanSuppression())
        assertTrue(reason.safeAuditSummary().startsWith("DATE_TIME_SETTINGS_BLOCKED"))
    }
}
