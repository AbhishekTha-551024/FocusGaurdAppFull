package com.focusguard.app.feature.auth.domain.repository

import com.focusguard.app.core.common.result.AppResult
import com.focusguard.app.core.model.AuthUser
import com.focusguard.app.domain.policy.AuthGateMessage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

object AuthErrorCodes {
    const val CANCELLED = "AUTH-CANCELLED"
    const val NO_ACCOUNT = "AUTH-NO-ACCOUNT"
    const val NETWORK = "NET-AUTH"
    const val REVOKED_OR_DISABLED = "AUTH-REVOKED"
    const val INVALID_CREDENTIAL = "AUTH-INVALID"
    const val CONFIG_ERROR = "AUTH-CONFIG"
    const val SIGN_OUT_LOCKED = "AUTH-SIGNOUT-LOCKED"
    const val UNKNOWN = "AUTH-UNKNOWN"
}

/** Marker passed from UI callers so [AuthRepository] stays free of `android.*` types in domain. */
interface AuthUiHost

interface AuthRepository {
    val currentUser: Flow<AuthUser?>
    val isLoggedIn: Flow<Boolean>
    val syncCurrentUser: AuthUser?
    val authGateMessage: StateFlow<AuthGateMessage?>

    suspend fun signInWithGoogle(host: AuthUiHost): AppResult<AuthUser>
    suspend fun signOut(host: AuthUiHost): AppResult<Unit>
    fun clearAuthGateMessage()

    fun isSignOutLocked(): Boolean
    fun getSignOutLockReason(): String?
    suspend fun syncUserDeviceToFirestore(user: AuthUser, deviceId: String, force: Boolean = false)
}
