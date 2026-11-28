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
 * Exposes sensory feedback preferences (dial/switch haptics and subtle UI sounds)
 * without bloating SettingsViewModel.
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

    fun setDialHaptics(enabled: Boolean) {
        viewModelScope.launch { designPreferences.setDialHapticsEnabled(enabled) }
    }

    fun setDialSound(enabled: Boolean) {
        viewModelScope.launch { designPreferences.setDialSoundEnabled(enabled) }
    }
}
