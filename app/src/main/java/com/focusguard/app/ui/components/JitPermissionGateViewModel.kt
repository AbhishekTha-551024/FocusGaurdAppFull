package com.focusguard.app.ui.components

import android.content.Intent
import android.os.Build
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.focusguard.app.data.repository.PermissionStatusRepository
import com.focusguard.app.domain.model.FocusFeature
import com.focusguard.app.domain.model.GuardCapability
import com.focusguard.app.domain.model.PermissionGateResult
import com.focusguard.app.domain.policy.PermissionReGrantGrace
import com.focusguard.app.domain.usecase.EvaluatePermissionGateUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

data class JitGateUiState(
    val feature: FocusFeature? = null,
    val featureLabel: String = "",
    val result: PermissionGateResult? = null
) {
    val isVisible: Boolean get() = feature != null && result != null && result !is PermissionGateResult.Granted
}

@HiltViewModel
class JitPermissionGateViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val permissionStatusRepository: PermissionStatusRepository,
    private val evaluatePermissionGateUseCase: EvaluatePermissionGateUseCase,
    private val permissionReGrantGrace: PermissionReGrantGrace
) : ViewModel() {

    private companion object {
        const val KEY_PENDING_FEATURE = "jit_pending_feature"
        const val KEY_PENDING_LABEL = "jit_pending_label"
    }

    private val acknowledgedRationales = mutableSetOf<GuardCapability>()
    private var pendingContinuation: (() -> Unit)? = null

    private val _uiState = MutableStateFlow(restoreIfKilled())
    val uiState: StateFlow<JitGateUiState> = _uiState.asStateFlow()

    private fun restoreIfKilled(): JitGateUiState {
        val savedId = savedStateHandle.get<String>(KEY_PENDING_FEATURE) ?: return JitGateUiState()
        val savedLabel = savedStateHandle.get<String>(KEY_PENDING_LABEL).orEmpty()
        val feature = FocusFeature.fromFeatureId(savedId)
        val result = evaluate(feature)
        if (result is PermissionGateResult.Granted) {
            clearSavedKeys()
            return JitGateUiState()
        }
        return JitGateUiState(feature = feature, featureLabel = savedLabel, result = result)
    }

    fun checkOrPrompt(
        feature: FocusFeature,
        featureLabel: String,
        onGranted: () -> Unit
    ): Boolean {
        permissionStatusRepository.refresh()
        val result = evaluate(feature)
        if (result is PermissionGateResult.Granted) {
            clearPending()
            onGranted()
            return true
        }
        pendingContinuation = onGranted
        savedStateHandle[KEY_PENDING_FEATURE] = feature.featureId
        savedStateHandle[KEY_PENDING_LABEL] = featureLabel
        _uiState.value = JitGateUiState(feature = feature, featureLabel = featureLabel, result = result)
        return false
    }

    fun acknowledgeRationale() {
        val current = _uiState.value
        val feature = current.feature ?: return
        val result = current.result as? PermissionGateResult.NeedsRationale ?: return
        acknowledgedRationales.addAll(result.missing)
        _uiState.value = current.copy(result = evaluate(feature))
    }

    fun onResumeReEvaluate(onRestoredGrant: ((FocusFeature) -> Unit)? = null) {
        val current = _uiState.value
        val feature = current.feature ?: return
        permissionStatusRepository.refresh()
        val updated = evaluate(feature)
        if (updated is PermissionGateResult.Granted) {
            permissionReGrantGrace.cancel()
            val action = pendingContinuation
            clearPending()
            if (action != null) {
                action()
            } else {
                onRestoredGrant?.invoke(feature)
            }
        } else {
            _uiState.value = current.copy(result = updated)
        }
    }

    fun intentFor(capability: GuardCapability): Intent {
        val cm = permissionStatusRepository.capabilityManager
        return cm.getIntentForCapability(cm.toPlatformCapability(capability))
    }

    fun onGrantRequested(capability: GuardCapability) {
        val result = _uiState.value.result as? PermissionGateResult.NeedsSettings ?: return
        if (capability !in result.missing) return
        if (capability == GuardCapability.ACCESSIBILITY ||
            capability == GuardCapability.USAGE_ACCESS
        ) {
            permissionReGrantGrace.startGraceWindow()
        }
    }

    fun appInfoIntent(): Intent = permissionStatusRepository.capabilityManager.getAppInfoIntent()

    fun dismiss() = clearPending()

    private fun evaluate(feature: FocusFeature): PermissionGateResult {
        val cm = permissionStatusRepository.capabilityManager
        return evaluatePermissionGateUseCase(
            feature = feature,
            grantedCapabilities = cm.getDomainGrantMap(),
            acknowledgedRationales = acknowledgedRationales,
            sdkInt = Build.VERSION.SDK_INT,
            isSideloadedRestricted = cm.isSideloadedRestricted()
        )
    }

    private fun clearPending() {
        pendingContinuation = null
        clearSavedKeys()
        _uiState.value = JitGateUiState()
    }

    private fun clearSavedKeys() {
        savedStateHandle.remove<String>(KEY_PENDING_FEATURE)
        savedStateHandle.remove<String>(KEY_PENDING_LABEL)
    }
}
