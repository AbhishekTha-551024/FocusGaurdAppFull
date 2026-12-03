package com.focusguard.app.feature.auth.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focusguard.app.core.common.result.AppError
import com.focusguard.app.core.common.result.AppResult
import com.focusguard.app.feature.auth.data.AndroidAuthUiHost
import com.focusguard.app.feature.auth.domain.repository.AuthErrorCodes
import com.focusguard.app.feature.auth.domain.repository.AuthRepository
import com.focusguard.app.feature.auth.domain.repository.AuthUiHost
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val initialUser = authRepository.syncCurrentUser
    private val _uiState = MutableStateFlow(
        AuthUiState(
            user = initialUser,
            gateMessage = authRepository.authGateMessage.value,
            isAuthResolved = initialUser != null
        )
    )
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private var signInJob: Job? = null
    private var signOutJob: Job? = null

    init {
        viewModelScope.launch {
            authRepository.currentUser.collect { user ->
                _uiState.update { state ->
                    state.copy(
                        user = user,
                        errorKind = if (user != null) null else state.errorKind,
                        errorMessage = if (user != null) null else state.errorMessage,
                        canAddGoogleAccount = if (user != null) false else state.canAddGoogleAccount,
                        isAuthResolved = true
                    )
                }
            }
        }
        viewModelScope.launch {
            authRepository.authGateMessage.collect { gateMsg ->
                _uiState.update { it.copy(gateMessage = gateMsg) }
            }
        }
    }

    fun signInWithGoogle(activityContext: Context) {
        signIn(AndroidAuthUiHost(activityContext))
    }

    fun signIn(host: AuthUiHost) {
        if (_uiState.value.isLoading || signInJob?.isActive == true) return
        _uiState.update {
            it.copy(
                isLoading = true,
                errorKind = null,
                errorMessage = null,
                canAddGoogleAccount = false
            )
        }
        authRepository.clearAuthGateMessage()

        signInJob = viewModelScope.launch {
            try {
                when (val result = authRepository.signInWithGoogle(host)) {
                    is AppResult.Success -> {
                        _uiState.update {
                            it.copy(
                                user = result.data,
                                isLoading = false,
                                errorKind = null,
                                errorMessage = null,
                                gateMessage = null,
                                canAddGoogleAccount = false,
                                isAuthResolved = true
                            )
                        }
                    }
                    is AppResult.Failure -> {
                        val kind = mapErrorToKind(result.error)
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorKind = kind,
                                errorMessage = null,
                                canAddGoogleAccount = kind == AuthErrorKind.NO_ACCOUNT,
                                isAuthResolved = true
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorKind = AuthErrorKind.UNKNOWN,
                        errorMessage = null,
                        canAddGoogleAccount = false,
                        isAuthResolved = true
                    )
                }
            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    fun signOut(activityContext: Context) {
        signOut(AndroidAuthUiHost(activityContext))
    }

    fun signOut(host: AuthUiHost) {
        if (_uiState.value.isLoading || signOutJob?.isActive == true) return
        _uiState.update { it.copy(isLoading = true, errorKind = null, errorMessage = null) }

        signOutJob = viewModelScope.launch {
            try {
                when (val result = authRepository.signOut(host)) {
                    is AppResult.Success -> {
                        _uiState.update {
                            it.copy(
                                user = null,
                                isLoading = false,
                                errorKind = null,
                                errorMessage = null,
                                gateMessage = null,
                                canAddGoogleAccount = false,
                                isAuthResolved = true
                            )
                        }
                    }
                    is AppResult.Failure -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorKind = mapErrorToKind(result.error),
                                errorMessage = result.error.message,
                                isAuthResolved = true
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorKind = AuthErrorKind.UNKNOWN,
                        errorMessage = null,
                        isAuthResolved = true
                    )
                }
            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    fun clearError() {
        _uiState.update {
            it.copy(
                errorKind = null,
                errorMessage = null,
                canAddGoogleAccount = false
            )
        }
    }

    private fun mapErrorToKind(error: AppError): AuthErrorKind = when (error.code) {
        AuthErrorCodes.CANCELLED -> AuthErrorKind.CANCELLED
        AuthErrorCodes.NO_ACCOUNT -> AuthErrorKind.NO_ACCOUNT
        AuthErrorCodes.NETWORK -> AuthErrorKind.NETWORK
        AuthErrorCodes.REVOKED_OR_DISABLED -> AuthErrorKind.REVOKED_OR_DISABLED
        AuthErrorCodes.INVALID_CREDENTIAL -> AuthErrorKind.INVALID_CREDENTIAL
        AuthErrorCodes.CONFIG_ERROR -> AuthErrorKind.CONFIG_ERROR
        AuthErrorCodes.SIGN_OUT_LOCKED -> AuthErrorKind.SIGN_OUT_LOCKED
        else -> if (error is AppError.NetworkError) AuthErrorKind.NETWORK else AuthErrorKind.UNKNOWN
    }
}
