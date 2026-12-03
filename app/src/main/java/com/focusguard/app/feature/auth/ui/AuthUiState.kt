package com.focusguard.app.feature.auth.ui

import com.focusguard.app.core.model.AuthUser
import com.focusguard.app.domain.policy.AuthGateMessage

enum class AuthErrorKind {
    CANCELLED,
    NO_ACCOUNT,
    NETWORK,
    REVOKED_OR_DISABLED,
    INVALID_CREDENTIAL,
    CONFIG_ERROR,
    SIGN_OUT_LOCKED,
    UNKNOWN
}

/**
 * Immutable UI State for Authentication operations.
 */
data class AuthUiState(
    val user: AuthUser? = null,
    val isLoading: Boolean = false,
    val errorKind: AuthErrorKind? = null,
    val errorMessage: String? = null,
    val gateMessage: AuthGateMessage? = null,
    val canAddGoogleAccount: Boolean = false,
    val isAuthResolved: Boolean = false
)
