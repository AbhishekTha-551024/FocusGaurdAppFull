package com.focusguard.app.feature.session.ui

import com.focusguard.app.core.model.AppInfo
import com.focusguard.app.domain.policy.AllowedAppPreset

sealed interface SessionUiEvent {
    data class SetDuration(val minutes: Int) : SessionUiEvent
    data class SetSearchQuery(val query: String) : SessionUiEvent
    data class TogglePackageInSuitcase(val packageName: String) : SessionUiEvent
    data class ApplyPreset(val preset: AllowedAppPreset) : SessionUiEvent
    data class QuickPackUtilities(val apps: List<AppInfo>) : SessionUiEvent
    data object StartSession : SessionUiEvent
    data object OpenPackingDialog : SessionUiEvent
    data object ClosePackingDialog : SessionUiEvent
}
