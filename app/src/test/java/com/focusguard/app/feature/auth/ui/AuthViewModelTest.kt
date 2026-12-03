package com.focusguard.app.feature.auth.ui

import com.focusguard.app.core.common.result.AppError
import com.focusguard.app.core.common.result.AppResult
import com.focusguard.app.core.model.AuthUser
import com.focusguard.app.domain.policy.AuthGateMessage
import com.focusguard.app.feature.auth.domain.repository.AuthErrorCodes
import com.focusguard.app.feature.auth.domain.repository.AuthRepository
import com.focusguard.app.feature.auth.domain.repository.AuthUiHost
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private object TestHost : AuthUiHost

    private val sampleUser = AuthUser(
        id = "uid-1",
        displayName = "Focus User",
        email = "user@example.test",
        photoUrl = null
    )

    @Test
    fun signInSuccess_updatesUserAndClearsLoadingAndErrors() = runTest {
        val repo = FakeAuthRepository().apply {
            nextSignInResult = AppResult.Success(sampleUser)
        }
        val vm = AuthViewModel(repo)
        advanceUntilIdle()

        vm.signIn(TestHost)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(sampleUser, state.user)
        assertFalse(state.isLoading)
        assertNull(state.errorKind)
        assertNull(state.errorMessage)
        assertFalse(state.canAddGoogleAccount)
        assertTrue(state.isAuthResolved)
    }

    @Test
    fun signInCancelled_keepsUserSignedOutWithCancelledKindAndNoCrash() = runTest {
        val repo = FakeAuthRepository().apply {
            nextSignInResult = AppResult.Failure(
                AppError.AuthError(AuthErrorCodes.CANCELLED, "Cancelled")
            )
        }
        val vm = AuthViewModel(repo)
        advanceUntilIdle()

        vm.signIn(TestHost)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertNull(state.user)
        assertFalse(state.isLoading)
        assertEquals(AuthErrorKind.CANCELLED, state.errorKind)
        assertFalse(state.canAddGoogleAccount)
        assertTrue(state.isAuthResolved)
    }

    @Test
    fun signInNoAccount_setsNoAccountKindAndEnablesAddAccountAction() = runTest {
        val repo = FakeAuthRepository().apply {
            nextSignInResult = AppResult.Failure(
                AppError.AuthError(AuthErrorCodes.NO_ACCOUNT, "No Google account")
            )
        }
        val vm = AuthViewModel(repo)
        advanceUntilIdle()

        vm.signIn(TestHost)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertNull(state.user)
        assertFalse(state.isLoading)
        assertEquals(AuthErrorKind.NO_ACCOUNT, state.errorKind)
        assertTrue(state.canAddGoogleAccount)
    }

    @Test
    fun signInNetworkError_setsNetworkKind() = runTest {
        val repo = FakeAuthRepository().apply {
            nextSignInResult = AppResult.Failure(
                AppError.NetworkError(AuthErrorCodes.NETWORK, "Offline")
            )
        }
        val vm = AuthViewModel(repo)
        advanceUntilIdle()

        vm.signIn(TestHost)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertNull(state.user)
        assertFalse(state.isLoading)
        assertEquals(AuthErrorKind.NETWORK, state.errorKind)
        assertFalse(state.canAddGoogleAccount)
    }

    @Test
    fun doubleTapWhileInFlight_firesOnlyOneRepositoryRequest() = runTest {
        val gate = CompletableDeferred<AppResult<AuthUser>>()
        val repo = FakeAuthRepository().apply {
            pendingSignInGate = gate
        }
        val vm = AuthViewModel(repo)
        advanceUntilIdle()

        vm.signIn(TestHost)
        vm.signIn(TestHost)

        assertTrue(vm.uiState.value.isLoading)
        advanceUntilIdle()
        assertEquals(1, repo.signInCallCount)

        vm.signIn(TestHost)
        assertEquals(1, repo.signInCallCount)

        gate.complete(AppResult.Success(sampleUser))
        advanceUntilIdle()

        assertEquals(1, repo.signInCallCount)
        assertEquals(sampleUser, vm.uiState.value.user)
        assertFalse(vm.uiState.value.isLoading)
    }

    @Test
    fun revokedSessionNotice_propagatesToState_andClearsOnSuccessfulSignIn() = runTest {
        val repo = FakeAuthRepository().apply {
            nextSignInResult = AppResult.Success(sampleUser)
        }
        val vm = AuthViewModel(repo)
        advanceUntilIdle()

        repo.emitGateMessage(AuthGateMessage.SESSION_REVOKED_OR_DISABLED)
        advanceUntilIdle()
        assertEquals(AuthGateMessage.SESSION_REVOKED_OR_DISABLED, vm.uiState.value.gateMessage)

        vm.signIn(TestHost)
        advanceUntilIdle()
        assertNull(vm.uiState.value.gateMessage)
        assertEquals(sampleUser, vm.uiState.value.user)
    }

    @Test
    fun signOut_clearsUserWithoutSettingError() = runTest {
        val repo = FakeAuthRepository().apply {
            nextSignInResult = AppResult.Success(sampleUser)
        }
        val vm = AuthViewModel(repo)
        vm.signIn(TestHost)
        advanceUntilIdle()
        assertEquals(sampleUser, vm.uiState.value.user)

        vm.signOut(TestHost)
        advanceUntilIdle()
        assertNull(vm.uiState.value.user)
        assertNull(vm.uiState.value.errorKind)
        assertNull(vm.uiState.value.errorMessage)
        assertFalse(vm.uiState.value.isLoading)
    }

    @Test
    fun revokedGateMessageSurvivesUserClearedEmission() = runTest {
        val repo = FakeAuthRepository().apply {
            nextSignInResult = AppResult.Success(sampleUser)
        }
        val vm = AuthViewModel(repo)
        vm.signIn(TestHost)
        advanceUntilIdle()

        repo.emitGateMessage(AuthGateMessage.SESSION_REVOKED_OR_DISABLED)
        repo.emitUserCleared()
        advanceUntilIdle()

        assertNull(vm.uiState.value.user)
        assertEquals(AuthGateMessage.SESSION_REVOKED_OR_DISABLED, vm.uiState.value.gateMessage)
    }

    private class FakeAuthRepository : AuthRepository {
        private val userFlow = MutableStateFlow<AuthUser?>(null)
        private val gateMsgFlow = MutableStateFlow<AuthGateMessage?>(null)

        fun emitGateMessage(msg: AuthGateMessage?) {
            gateMsgFlow.value = msg
        }

        fun emitUserCleared() {
            userFlow.value = null
        }

        var signInCallCount: Int = 0
        var nextSignInResult: AppResult<AuthUser> = AppResult.Failure(
            AppError.UnknownError(AuthErrorCodes.UNKNOWN, "Unconfigured")
        )
        var pendingSignInGate: CompletableDeferred<AppResult<AuthUser>>? = null

        override val currentUser: Flow<AuthUser?> = userFlow.asStateFlow()
        override val isLoggedIn: Flow<Boolean> = userFlow.map { it != null }
        override val syncCurrentUser: AuthUser? get() = userFlow.value
        override val authGateMessage: StateFlow<AuthGateMessage?> = gateMsgFlow.asStateFlow()

        override suspend fun signInWithGoogle(host: AuthUiHost): AppResult<AuthUser> {
            signInCallCount++
            val result = pendingSignInGate?.await() ?: nextSignInResult
            if (result is AppResult.Success) {
                userFlow.value = result.data
            }
            return result
        }

        override suspend fun signOut(host: AuthUiHost): AppResult<Unit> {
            userFlow.value = null
            return AppResult.Success(Unit)
        }

        override fun clearAuthGateMessage() {
            gateMsgFlow.value = null
        }

        override fun isSignOutLocked(): Boolean = false
        override fun getSignOutLockReason(): String? = null
        override suspend fun syncUserDeviceToFirestore(user: AuthUser, deviceId: String, force: Boolean) = Unit
    }

    class MainDispatcherRule : TestWatcher() {
        private val dispatcher = StandardTestDispatcher()

        override fun starting(description: Description) {
            Dispatchers.setMain(dispatcher)
        }

        override fun finished(description: Description) {
            Dispatchers.resetMain()
        }
    }
}
