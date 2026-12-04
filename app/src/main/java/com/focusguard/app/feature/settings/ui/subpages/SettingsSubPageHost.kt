package com.focusguard.app.feature.settings.ui.subpages

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focusguard.app.feature.settings.ui.SettingsAppearanceViewModel
import com.focusguard.app.feature.settings.ui.SettingsViewModel

@Composable
fun SettingsSubPageHost(
    subPage: SettingsSubPage,
    settingsViewModel: SettingsViewModel,
    appearanceViewModel: SettingsAppearanceViewModel,
    onOpenPaywall: () -> Unit,
    onBack: () -> Unit
) {
    val settingsUiState by settingsViewModel.uiState.collectAsStateWithLifecycle()
    val wallpaperBitmap by settingsViewModel.wallpaperBitmap.collectAsStateWithLifecycle()
    val previewWallpaperBitmap by appearanceViewModel.previewWallpaper.collectAsStateWithLifecycle()
    val isPro by appearanceViewModel.isPro.collectAsStateWithLifecycle()
    val wallpaperError by settingsViewModel.wallpaperError.collectAsStateWithLifecycle()
    val themeMode by appearanceViewModel.themeMode.collectAsStateWithLifecycle()
    val soundsEnabled by appearanceViewModel.dialSoundEnabled.collectAsStateWithLifecycle()
    val hapticsEnabled by appearanceViewModel.dialHapticsEnabled.collectAsStateWithLifecycle()

    when (subPage) {
        SettingsSubPage.THEME -> ThemeSettingsScreen(
            selectedMode = themeMode,
            onSelectMode = appearanceViewModel::setThemeMode,
            onBack = onBack
        )
        SettingsSubPage.SOUND -> SoundSettingsScreen(
            soundsEnabled = soundsEnabled,
            hapticsEnabled = hapticsEnabled,
            onToggleSounds = appearanceViewModel::setDialSound,
            onToggleHaptics = appearanceViewModel::setDialHaptics,
            onBack = onBack
        )
        SettingsSubPage.OVERLAY -> OverlaySettingsScreen(
            uiState = settingsUiState,
            isPro = isPro,
            wallpaperBitmap = wallpaperBitmap,
            previewWallpaperBitmap = previewWallpaperBitmap,
            wallpaperError = wallpaperError,
            onDismissWallpaperError = settingsViewModel::clearWallpaperError,
            onToggleShowMessage = settingsViewModel::setShowBlockMessage,
            onToggleShowDetails = settingsViewModel::setShowBlockDetails,
            onSaveCustomMessage = settingsViewModel::setCustomBlockMessage,
            onPickWallpaper = settingsViewModel::saveWallpaperFromUri,
            onPreviewWallpaper = appearanceViewModel::loadPreviewWallpaper,
            onClearPreviewWallpaper = appearanceViewModel::clearPreviewWallpaper,
            onRemoveWallpaper = settingsViewModel::clearWallpaper,
            onSelectPreset = settingsViewModel::setOverlayPreset,
            onDimAlphaChange = settingsViewModel::setOverlayDimAlpha,
            onSetCountdown = settingsViewModel::setBlockCountdownSeconds,
            onToggleDailyQuotes = settingsViewModel::setDailyQuotesEnabled,
            onSelectQuoteCategory = settingsViewModel::setDailyQuotesCategory,
            onPreviewOverlay = { presetId, dimAlpha, customMessage ->
                appearanceViewModel.previewOverlayDraft(
                    presetId = presetId,
                    dimAlpha = dimAlpha,
                    countdownSeconds = settingsUiState.blockCountdownSeconds,
                    customMessage = customMessage
                )
            },
            onApplyProDraft = { uri, remove, preset, dim, showMsg, showDet, msg, quotesEnabled, quotesCat ->
                appearanceViewModel.applyOverlayDraft(
                    wallpaperUri = uri,
                    removeWallpaper = remove,
                    presetId = preset,
                    dimAlpha = dim,
                    showMessage = showMsg,
                    showDetails = showDet,
                    customMessage = msg,
                    dailyQuotesEnabled = quotesEnabled,
                    dailyQuotesCategory = quotesCat
                )
            },
            onOpenPaywall = onOpenPaywall,
            onChallengeSuccess = settingsViewModel::onChallengeSuccess,
            onCancelChallenge = settingsViewModel::onCancelChallenge,
            onBack = {
                appearanceViewModel.clearPreviewWallpaper()
                onBack()
            }
        )
        SettingsSubPage.NOTICE -> NoticeScreen(onBack = onBack)
        SettingsSubPage.FAQ -> FaqScreen(onBack = onBack)
        SettingsSubPage.FEEDBACK -> SendFeedbackScreen(onBack = onBack)
        SettingsSubPage.COPYRIGHT -> CopyrightReportScreen(onBack = onBack)
        SettingsSubPage.ABOUT -> AboutScreen(onBack = onBack)
    }
}
