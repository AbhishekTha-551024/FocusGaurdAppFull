package com.focusguard.app.feature.settings.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focusguard.app.core.datastore.DesignPreferences
import com.focusguard.app.domain.model.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Exposes sensory feedback and appearance preferences (ThemeMode, notices read watermark,
 * dial/switch haptics and subtle UI sounds) without bloating SettingsViewModel.
 */
@HiltViewModel
class SettingsAppearanceViewModel @Inject constructor(
    private val designPreferences: DesignPreferences
) : ViewModel() {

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
}
