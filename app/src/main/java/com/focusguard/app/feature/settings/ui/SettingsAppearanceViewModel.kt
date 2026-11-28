package com.focusguard.app.feature.settings.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focusguard.app.core.datastore.DesignPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Exposes sensory feedback (dial/switch haptics and subtle UI sounds) and AMOLED
 * true-black canvas preferences without bloating SettingsViewModel.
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

    val amoledDarkEnabled: StateFlow<Boolean> = designPreferences.amoledDarkEnabled.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), designPreferences.syncAmoledDarkEnabled
    )

    fun setDialHaptics(enabled: Boolean) {
        viewModelScope.launch { designPreferences.setDialHapticsEnabled(enabled) }
    }

    fun setDialSound(enabled: Boolean) {
        viewModelScope.launch { designPreferences.setDialSoundEnabled(enabled) }
    }

    fun setAmoledDark(enabled: Boolean) {
        viewModelScope.launch { designPreferences.setAmoledDarkEnabled(enabled) }
    }
}
