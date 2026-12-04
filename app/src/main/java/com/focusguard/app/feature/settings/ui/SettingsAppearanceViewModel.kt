package com.focusguard.app.feature.settings.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focusguard.app.core.datastore.DesignPreferences
import com.focusguard.app.domain.model.QuoteCategory
import com.focusguard.app.domain.model.ThemeMode
import com.focusguard.app.feature.settings.application.SettingsOverlayUseCase
import com.focusguard.app.feature.subscription.data.BillingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Exposes sensory feedback, appearance preferences, and Pro overlay draft helpers
 * without bloating SettingsViewModel.
 */
@HiltViewModel
class SettingsAppearanceViewModel @Inject constructor(
    private val designPreferences: DesignPreferences,
    private val overlayUseCase: SettingsOverlayUseCase,
    billingRepository: BillingRepository
) : ViewModel() {

    val isPro: StateFlow<Boolean> = billingRepository.state
        .map { it.isPro }
        .stateIn(viewModelScope, SharingStarted.Eagerly, billingRepository.state.value.isPro)

    val previewWallpaper: StateFlow<Bitmap?> = overlayUseCase.previewWallpaper

    val dialHapticsEnabled: StateFlow<Boolean> = designPreferences.dialHapticsEnabled.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), designPreferences.syncDialHapticsEnabled
    )

    val dialSoundEnabled: StateFlow<Boolean> = designPreferences.dialSoundEnabled.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), designPreferences.syncDialSoundEnabled
    )

    val themeMode: StateFlow<ThemeMode> = designPreferences.themeMode.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), designPreferences.syncThemeMode
    )

    val lastReadNoticeVersion: StateFlow<String> = designPreferences.lastReadNoticeVersion.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), designPreferences.syncLastReadNoticeVersion
    )

    fun setDialHaptics(enabled: Boolean) {
        viewModelScope.launch { designPreferences.setDialHapticsEnabled(enabled) }
    }

    fun setDialSound(enabled: Boolean) {
        viewModelScope.launch { designPreferences.setDialSoundEnabled(enabled) }
    }

    fun setThemeMode(mode: ThemeMode) {
        // Persist synchronous mirror first so overlays/next frames never see a stale value, and let
        // FocusGuardTheme animate the transition in-place without AppCompat recreation flicker.
        designPreferences.writeThemeModeSync(mode)
        viewModelScope.launch { designPreferences.setThemeMode(mode) }
    }

    fun markNoticesRead(latestVersion: String) {
        viewModelScope.launch { designPreferences.setLastReadNoticeVersion(latestVersion) }
    }

    fun loadPreviewWallpaper(uri: Uri) {
        viewModelScope.launch { overlayUseCase.loadPreviewWallpaper(uri) }
    }

    fun clearPreviewWallpaper() = overlayUseCase.clearPreviewWallpaper()

    fun previewOverlayDraft(
        presetId: Int,
        dimAlpha: Float,
        countdownSeconds: Int,
        customMessage: String
    ) = overlayUseCase.previewOverlay(presetId, dimAlpha, countdownSeconds, customMessage)

    fun applyOverlayDraft(
        wallpaperUri: Uri?,
        removeWallpaper: Boolean,
        presetId: Int,
        dimAlpha: Float,
        showMessage: Boolean,
        showDetails: Boolean,
        customMessage: String,
        dailyQuotesEnabled: Boolean,
        dailyQuotesCategory: QuoteCategory
    ) {
        viewModelScope.launch {
            overlayUseCase.applyOverlayDraft(
                wallpaperUri = wallpaperUri,
                removeWallpaper = removeWallpaper,
                presetId = presetId,
                dimAlpha = dimAlpha,
                showMessage = showMessage,
                showDetails = showDetails,
                customMessage = customMessage,
                dailyQuotesEnabled = dailyQuotesEnabled,
                dailyQuotesCategory = dailyQuotesCategory
            )
        }
    }
}
