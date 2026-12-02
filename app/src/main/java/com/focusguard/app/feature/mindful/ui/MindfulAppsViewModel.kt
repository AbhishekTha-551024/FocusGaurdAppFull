package com.focusguard.app.feature.mindful.ui

import android.content.Context
import com.focusguard.app.core.common.result.AppResult
import com.focusguard.app.R
import com.focusguard.app.domain.policy.MindfulTimingPolicy
import com.focusguard.app.feature.mindful.domain.usecase.MindfulDurationSettingsUseCase
import java.io.IOException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focusguard.app.core.model.ChallengeType
import com.focusguard.app.core.model.ChangeType
import com.focusguard.app.core.model.ActiveChallengeState
import com.focusguard.app.core.model.AppInfo
import com.focusguard.app.data.repository.FocusGuardRepository
import com.focusguard.app.feature.mindful.domain.usecase.ActivateMindfulChallengeUseCase
import com.focusguard.app.feature.mindful.domain.usecase.GetMindfulAppsUseCase
import com.focusguard.app.feature.mindful.domain.usecase.ToggleMindfulAppUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MindfulAppsViewModel @Inject constructor(
    private val getMindfulAppsUseCase: GetMindfulAppsUseCase,
    private val toggleMindfulAppUseCase: ToggleMindfulAppUseCase,
    private val activateMindfulChallengeUseCase: ActivateMindfulChallengeUseCase,
    private val focusGuardRepository: FocusGuardRepository,
    private val durationSettings: MindfulDurationSettingsUseCase,
    @ApplicationContext private val appContext: Context
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val _activeChallenge = MutableStateFlow<ActiveChallengeState?>(null)
    private val _pendingAccountabilityApp = MutableStateFlow<AppInfo?>(null)
    private val _pendingConfirmAddApp = MutableStateFlow<AppInfo?>(null)

    private data class LocalMindfulState(
        val activeChallenge: ActiveChallengeState?,
        val pendingAccountabilityApp: AppInfo?,
        val pendingConfirmAddApp: AppInfo?
    )

    private val localStateFlow = combine(
        _activeChallenge,
        _pendingAccountabilityApp,
        _pendingConfirmAddApp
    ) { challenge, pendingApp, confirmAdd ->
        LocalMindfulState(challenge, pendingApp, confirmAdd)
    }

    private data class MindfulAppLists(
        val paused: List<AppInfo>,
        val available: List<AppInfo>,
        val allowances: Map<String, Int>
    )

    private val appsFlow = combine(
        getMindfulAppsUseCase.getInstalledApps(),
        getMindfulAppsUseCase.getMindfulApps(),
        _searchQuery
    ) { installedApps, mindfulEntities, query ->
        val allowances = mindfulEntities.associate {
            it.packageName to MindfulTimingPolicy.coerceAllowanceMinutes(it.defaultAllowanceMinutes)
        }

        val filteredApps = if (query.isBlank()) {
            installedApps
        } else {
            installedApps.filter {
                it.appName.contains(query, ignoreCase = true) ||
                        it.packageName.contains(query, ignoreCase = true)
            }
        }

        val mindful = filteredApps.filter { it.packageName in allowances }
            .sortedBy { it.appName.lowercase() }

        val available = filteredApps.filter { it.packageName !in allowances }
            .sortedBy { it.appName.lowercase() }

        MindfulAppLists(mindful, available, allowances)
    }

    val uiState: StateFlow<MindfulAppsUiState> = combine(
        appsFlow,
        localStateFlow,
        focusGuardRepository.challengeSettings,
        durationSettings.breathSeconds
    ) { (mindful, available, allowances), local, challengeSettings, breathSeconds ->
        MindfulAppsUiState(
            breathSeconds = breathSeconds,
            isLoading = false,
            searchQuery = _searchQuery.value,
            mindfulApps = mindful,
            allowancesByPackage = allowances,
            availableApps = available,
            activeChallenge = local.activeChallenge,
            isChallengeActive = challengeSettings.isChallengeActive,
            challengeType = challengeSettings.type,
            commitmentSentence = challengeSettings.commitmentSentence,
            pendingAccountabilityApp = local.pendingAccountabilityApp,
            pendingConfirmAddApp = local.pendingConfirmAddApp
        )
    }.flowOn(Dispatchers.Default)
    .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MindfulAppsUiState(isLoading = true)
    )

    suspend fun saveDuration(target: MindfulDurationTarget, value: Int): Int? = when (target) {
        MindfulDurationTarget.Breath -> saveBreathSeconds(value)
        is MindfulDurationTarget.Allowance -> saveAllowanceMinutes(target, value)
    }

    private suspend fun saveBreathSeconds(seconds: Int): Int? {
        if (!MindfulTimingPolicy.isBreathSecondsValid(seconds)) return R.string.mindful_breath_range
        return try {
            durationSettings.saveBreathSeconds(seconds)
            null
        } catch (_: IOException) {
            R.string.duration_picker_save_error
        }
    }

    private suspend fun saveAllowanceMinutes(target: MindfulDurationTarget.Allowance, minutes: Int): Int? {
        if (!MindfulTimingPolicy.isAllowanceMinutesValid(minutes)) return R.string.mindful_allowance_range
        val current = when (val result = durationSettings.readAllowanceMinutes(target.packageName)) {
            is AppResult.Success -> result.data ?: return R.string.mindful_allowance_app_removed
            is AppResult.Failure -> return R.string.duration_picker_save_error
        }
        if (minutes == current) return null
        if (minutes < current) {
            val result = durationSettings.reduceAllowanceMinutes(target.packageName, minutes)
            return if (result is AppResult.Success && result.data) null else R.string.duration_picker_save_error
        }
        val challenge = focusGuardRepository.challengeSettings.first()
        if (!challenge.isChallengeActive) return R.string.mindful_allowance_challenge_required
        if (challenge.type == ChallengeType.PARTNER) return R.string.mindful_allowance_partner_unavailable
        _activeChallenge.value = ActiveChallengeState(
            changeType = ChangeType.INCREASE_MINDFUL_ALLOWANCE,
            targetId = target.packageName,
            targetName = target.appName,
            targetPayload = minutes.toString(),
            description = appContext.getString(R.string.mindful_allowance_challenge_action, target.appName, minutes)
        )
        return null
    }

    fun onEvent(event: MindfulAppsUiEvent) {
        when (event) {
            is MindfulAppsUiEvent.OnSearchQueryChange -> onSearchQueryChange(event.query)
            is MindfulAppsUiEvent.ToggleMindfulApp -> toggleMindfulApp(event.app, event.enable)
            is MindfulAppsUiEvent.ConfirmAddMindfulApp -> confirmAddMindfulApp(event.app)
            is MindfulAppsUiEvent.DismissAddMindfulApp -> dismissAddMindfulApp()
            is MindfulAppsUiEvent.OnActivateChallenge -> onActivateChallengeForApp(event.type, event.sentence)
            is MindfulAppsUiEvent.OnDismissAccountability -> onDismissAccountabilityRequired()
            is MindfulAppsUiEvent.OnChallengeSuccess -> onChallengeSuccess(event.context)
            is MindfulAppsUiEvent.OnCancelChallenge -> onCancelChallenge()
        }
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun toggleMindfulApp(app: AppInfo, enable: Boolean) {
        viewModelScope.launch {
            if (enable) {
                if (!uiState.value.isChallengeActive) {
                    _pendingAccountabilityApp.value = app
                    return@launch
                }
                _pendingConfirmAddApp.value = app
            } else {
                if (uiState.value.isChallengeActive) {
                    _activeChallenge.value = ActiveChallengeState(
                        changeType = ChangeType.REMOVE_MINDFUL_APP,
                        targetId = app.packageName,
                        targetName = app.appName,
                        description = "remove ${app.appName} from Mindful Tracking"
                    )
                } else {
                    toggleMindfulAppUseCase.remove(app.packageName)
                }
            }
        }
    }

    fun confirmAddMindfulApp(app: AppInfo) {
        viewModelScope.launch {
            toggleMindfulAppUseCase.add(app, 5)
            _pendingConfirmAddApp.value = null
        }
    }

    fun dismissAddMindfulApp() {
        _pendingConfirmAddApp.value = null
    }

    fun onActivateChallengeForApp(newType: ChallengeType, sentence: String) {
        val app = _pendingAccountabilityApp.value ?: return
        viewModelScope.launch {
            activateMindfulChallengeUseCase(
                packageName = app.packageName,
                appName = app.appName,
                type = newType,
                sentence = sentence
            )
            _pendingAccountabilityApp.value = null
            _pendingConfirmAddApp.value = app
        }
    }

    fun onDismissAccountabilityRequired() {
        _pendingAccountabilityApp.value = null
    }

    fun onChallengeSuccess(context: Context) {
        val challenge = _activeChallenge.value ?: return
        viewModelScope.launch {
            val pending = focusGuardRepository.createPendingChange(
                changeType = challenge.changeType,
                targetId = challenge.targetId,
                targetName = challenge.targetName,
                targetPayload = challenge.targetPayload
            )
            focusGuardRepository.applyPendingChange(pending)
            if (challenge.changeType == ChangeType.REMOVE_MINDFUL_APP) {
                toggleMindfulAppUseCase.remove(challenge.targetId)
            }
            _activeChallenge.value = null
        }
    }

    fun onCancelChallenge() {
        _activeChallenge.value = null
    }

}
