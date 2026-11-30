package com.focusguard.app.feature.session.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focusguard.app.blockers.SessionBlockManager
import com.focusguard.app.core.common.result.AppResult
import com.focusguard.app.core.datastore.FocusGuardPreferences
import com.focusguard.app.core.model.AppInfo
import com.focusguard.app.domain.policy.AllowedAppPreset
import com.focusguard.app.domain.policy.AllowedAppsPolicy
import com.focusguard.app.domain.policy.EssentialAppEntry
import com.focusguard.app.feature.session.domain.repository.SessionRepository
import com.focusguard.app.feature.session.domain.usecase.GetSessionStateUseCase
import com.focusguard.app.feature.session.domain.usecase.StartSessionUseCase
import com.focusguard.app.feature.session.domain.usecase.UpdateSuitcaseUseCase
import com.focusguard.app.service.FocusSessionService
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SessionViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val getSessionStateUseCase: GetSessionStateUseCase,
    private val startSessionUseCase: StartSessionUseCase,
    private val updateSuitcaseUseCase: UpdateSuitcaseUseCase,
    private val sessionRepository: SessionRepository,
    private val sessionBlockManager: SessionBlockManager,
    private val preferences: FocusGuardPreferences
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val _selectedDuration = MutableStateFlow(preferences.syncSessionTotalMinutes)
    private val _showPackingDialog = MutableStateFlow(false)
    private val _errorMessage = MutableStateFlow<String?>(null)
    private val _draftSuitcase = MutableStateFlow(preferences.syncSuitcasePackages.map { it.lowercase() }.toSet())
    private val _essentialApps = MutableStateFlow<List<EssentialAppEntry>>(sessionRepository.getEssentialApps())
    private var latestInstalledApps: List<AppInfo> = emptyList()

    private val installedAppsRefresh = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val installedAppsFlow: Flow<List<AppInfo>> = installedAppsRefresh
        .flatMapLatest { generation -> getSessionStateUseCase.getInstalledApps(forceRefresh = generation > 0) }
        .onEach { apps ->
            latestInstalledApps = apps
            val essentials = sessionRepository.getEssentialApps()
            _essentialApps.value = essentials
            val installedSet = apps.map { it.packageName.lowercase() }.toSet()
            val essentialSet = essentials.map { it.packageName.lowercase() }.toSet()
            val pruned = AllowedAppsPolicy.pruneAndSanitize(_draftSuitcase.value, installedSet, essentialSet)
            if (pruned != _draftSuitcase.value) {
                _draftSuitcase.value = pruned
                updateSuitcaseUseCase(pruned)
            }
        }

    val uiState: StateFlow<SessionUiState> = combine(
        sessionBlockManager.sessionStateFlow,
        installedAppsFlow,
        _essentialApps,
        _searchQuery,
        _selectedDuration,
        _draftSuitcase,
        _showPackingDialog,
        _errorMessage
    ) { args: Array<Any?> ->
        val sessionState = args[0] as SessionBlockManager.SessionUiState
        @Suppress("UNCHECKED_CAST")
        val apps = args[1] as List<AppInfo>
        @Suppress("UNCHECKED_CAST")
        val essentials = args[2] as List<EssentialAppEntry>
        val query = args[3] as String
        val duration = args[4] as Int
        @Suppress("UNCHECKED_CAST")
        val draftSuitcase = args[5] as Set<String>
        val showPacking = args[6] as Boolean
        val err = args[7] as String?

        val essentialSet = essentials.map { it.packageName.lowercase() }.toSet()
        val effectivePacked = if (sessionState.isActive) {
            sessionState.packedPackages
                .map { it.lowercase() }
                .filter { it !in essentialSet && it != context.packageName.lowercase() }
                .toSet()
        } else {
            draftSuitcase
        }

        val selectableApps = apps.filter { app ->
            val pkg = app.packageName.lowercase()
            pkg !in essentialSet && !AllowedAppsPolicy.isForbiddenTamperPackage(pkg)
        }
        val filteredApps = if (query.isBlank()) {
            selectableApps
        } else {
            selectableApps.filter {
                it.appName.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true)
            }
        }
        val sortedApps = AllowedAppsPolicy.sortAppsForPicker(filteredApps, effectivePacked)

        SessionUiState(
            isActive = sessionState.isActive,
            endTimeMillis = sessionState.endTimeMillis,
            totalMinutes = if (sessionState.isActive) sessionState.totalMinutes else duration,
            remainingMillis = sessionState.remainingMillis,
            selectedDurationMinutes = duration,
            packedPackages = effectivePacked,
            availableApps = sortedApps,
            essentialApps = essentials,
            searchQuery = query,
            parachutesCount = sessionState.parachutesCount,
            totalSessionsCompleted = sessionState.totalSessionsCompleted,
            totalMinutesCompleted = sessionState.totalMinutesCompleted,
            showPackingDialog = showPacking,
            errorMessage = err
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SessionUiState(essentialApps = _essentialApps.value)
    )

    fun onEvent(event: SessionUiEvent) {
        when (event) {
            is SessionUiEvent.SetDuration -> setDuration(event.minutes)
            is SessionUiEvent.SetSearchQuery -> setSearchQuery(event.query)
            is SessionUiEvent.TogglePackageInSuitcase -> togglePackageInSuitcase(event.packageName)
            is SessionUiEvent.ApplyPreset -> applyPreset(event.preset)
            is SessionUiEvent.QuickPackUtilities -> quickPackUtilities(event.apps)
            is SessionUiEvent.StartSession -> startSession()
            is SessionUiEvent.OpenPackingDialog -> openPackingDialog()
            is SessionUiEvent.ClosePackingDialog -> closePackingDialog()
        }
    }

    fun setDuration(minutes: Int) {
        _selectedDuration.value = minutes
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun togglePackageInSuitcase(packageName: String) {
        if (sessionBlockManager.isSessionCurrentlyActive()) {
            _errorMessage.value = "Allowed apps are locked while Deep Focus is active."
            return
        }
        val normalized = packageName.lowercase()
        if (AllowedAppsPolicy.isForbiddenTamperPackage(normalized) || sessionBlockManager.isTamperOrSettingsPackage(normalized)) {
            _errorMessage.value = "Settings and app stores cannot be allowed during Deep Focus."
            return
        }
        val essentialSet = _essentialApps.value.map { it.packageName.lowercase() }.toSet()
        if (normalized in essentialSet) return

        val current = _draftSuitcase.value.toMutableSet()
        if (!current.remove(normalized)) {
            if (!AllowedAppsPolicy.canSelect(current, normalized)) return
            if (latestInstalledApps.none { it.packageName.equals(normalized, ignoreCase = true) }) return
            current.add(normalized)
        }
        _draftSuitcase.value = current
        _errorMessage.value = null
        viewModelScope.launch {
            updateSuitcaseUseCase(current)
        }
    }

    fun applyPreset(preset: AllowedAppPreset) {
        if (sessionBlockManager.isSessionCurrentlyActive()) {
            _errorMessage.value = "Allowed apps are locked while Deep Focus is active."
            return
        }
        val essentialSet = _essentialApps.value.map { it.packageName.lowercase() }.toSet()
        val resolved = AllowedAppsPolicy.resolvePreset(
            preset, latestInstalledApps.filterNot { sessionBlockManager.isTamperOrSettingsPackage(it.packageName) }, essentialSet
        )
        _draftSuitcase.value = resolved
        _errorMessage.value = null
        viewModelScope.launch {
            updateSuitcaseUseCase(resolved)
        }
    }

    fun quickPackUtilities(apps: List<AppInfo>) {
        if (latestInstalledApps.isEmpty() && apps.isNotEmpty()) {
            latestInstalledApps = apps
        }
        applyPreset(AllowedAppPreset.STUDY)
    }

    fun startSession() {
        viewModelScope.launch {
            val installedSet = getSessionStateUseCase.getInstalledApps(forceRefresh = true).first()
                .map { it.packageName.lowercase() }.toSet()
            val essentialSet = sessionRepository.getEssentialApps().map { it.packageName.lowercase() }.toSet()
            when (val result = startSessionUseCase(_selectedDuration.value, _draftSuitcase.value, installedSet, essentialSet)) {
                is AppResult.Success -> {
                    _showPackingDialog.value = false
                    FocusSessionService.start(context)
                    SessionLockActivity.start(context)
                }
                is AppResult.Failure -> {
                    _errorMessage.value = result.error.message
                }
            }
        }
    }

    fun openPackingDialog() {
        if (sessionBlockManager.isSessionCurrentlyActive()) {
            _errorMessage.value = "Allowed apps are locked while Deep Focus is active."
            return
        }
        _essentialApps.value = sessionRepository.getEssentialApps()
        installedAppsRefresh.update { it + 1 }
        _showPackingDialog.value = true
    }

    fun closePackingDialog() {
        _searchQuery.value = ""
        _showPackingDialog.value = false
    }
}
