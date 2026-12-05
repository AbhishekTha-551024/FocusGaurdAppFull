package com.focusguard.app.feature.auth.data.repository

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.focusguard.app.R
import com.focusguard.app.blockers.SessionBlockManager
import com.focusguard.app.core.common.privacy.LogPrivacy
import com.focusguard.app.core.common.result.AppError
import com.focusguard.app.core.common.result.AppResult
import com.focusguard.app.core.datastore.DirectBootStorage
import com.focusguard.app.core.datastore.FocusGuardPreferences
import com.focusguard.app.core.model.AuthUser
import com.focusguard.app.core.startup.CeStorageGate
import com.focusguard.app.data.repository.PartnershipRepository
import com.focusguard.app.domain.policy.AuthGateMessage
import com.focusguard.app.feature.auth.data.AndroidAuthUiHost
import com.focusguard.app.feature.auth.data.AuthErrorMapper
import com.focusguard.app.feature.auth.data.AuthNetworkProbe
import com.focusguard.app.feature.auth.domain.repository.AuthErrorCodes
import com.focusguard.app.feature.auth.domain.repository.AuthRepository
import com.focusguard.app.feature.auth.domain.repository.AuthUiHost
import com.focusguard.app.security.AuthConfig
import com.focusguard.app.feature.auth.data.GoogleSignInOptionKind
import com.focusguard.app.feature.auth.data.fetchGoogleCredentialWithFallback
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import dagger.Lazy
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton

private const val TAG = "AuthRepo"

@Singleton
class AuthRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefs: FocusGuardPreferences,
    private val ceStorageGate: CeStorageGate,
    private val firebaseAuthLazy: Lazy<FirebaseAuth>,
    private val firestoreLazy: Lazy<FirebaseFirestore>,
    private val sessionBlockManagerProvider: Provider<SessionBlockManager>,
    private val partnershipRepositoryProvider: Provider<PartnershipRepository>
) : AuthRepository {

    private val authScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val authStateMutex = Mutex()
    @Volatile
    private var isInteractiveAuthInFlight = false
    private var startupReconcileJob: Job? = null
    private val syncCache: SharedPreferences get() = DirectBootStorage.readCache(context)

    private val _authGateMessage = MutableStateFlow<AuthGateMessage?>(null)
    override val authGateMessage: StateFlow<AuthGateMessage?> = _authGateMessage.asStateFlow()

    override val currentUser: Flow<AuthUser?> = prefs.currentAuthUser
    override val isLoggedIn: Flow<Boolean> = prefs.currentAuthUser.map { it != null }
    override val syncCurrentUser: AuthUser? get() = prefs.syncAuthUser

    init {
        startupReconcileJob = authScope.launch {
            ceStorageGate.awaitUnlocked()
            val firebaseAuth = firebaseAuthLazy.get()
            attachAuthStateListener(firebaseAuth)
            reconcileStartupSession(firebaseAuth)
        }
    }

    private fun attachAuthStateListener(firebaseAuth: FirebaseAuth) {
        firebaseAuth.addAuthStateListener { auth ->
            if (isInteractiveAuthInFlight) return@addAuthStateListener
            val expectedUid = auth.currentUser?.uid
            authScope.launch {
                authStateMutex.withLock {
                    if (isInteractiveAuthInFlight) return@withLock
                    val latestUser = firebaseAuth.currentUser
                    if (latestUser?.uid != expectedUid) return@withLock
                    if (latestUser != null) {
                        val merged = latestUser.toAuthUser(prefs.syncAuthUser)
                        if (prefs.syncAuthUser != merged) prefs.saveAuthUser(merged)
                    } else if (prefs.syncIsLoggedIn) {
                        prefs.clearAuthUser()
                    }
                }
            }
        }
    }

    private suspend fun reconcileStartupSession(firebaseAuth: FirebaseAuth) {
        val firebaseUser = firebaseAuth.currentUser ?: run {
            authStateMutex.withLock {
                if (!isInteractiveAuthInFlight && firebaseAuth.currentUser == null && prefs.syncIsLoggedIn) prefs.clearAuthUser()
            }
            return
        }

        val initialUid = firebaseUser.uid
        try {
            firebaseUser.reload().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (AuthErrorMapper.isRevokedOrDisabled(e)) {
                authStateMutex.withLock {
                    val activeUid = firebaseAuth.currentUser?.uid
                    if (!isInteractiveAuthInFlight && (activeUid == null || activeUid == initialUid)) {
                        Log.w(TAG, "Cached Firebase session invalid/disabled (${e.javaClass.simpleName})")
                        handleRevokedOrDisabledLocked(context, firebaseAuth)
                    }
                }
                return
            }
            Log.d(TAG, "Startup auth reload deferred (${e.javaClass.simpleName})")
        }

        var syncedUser: AuthUser? = null
        authStateMutex.withLock {
            val latest = firebaseAuth.currentUser
            if (!isInteractiveAuthInFlight && latest != null && latest.uid == initialUid) {
                val verified = latest.toAuthUser(prefs.syncAuthUser)
                prefs.saveAuthUser(verified)
                syncedUser = verified
            }
        }
        syncedUser?.let { syncUserDeviceToFirestore(it, prefs.getOrCreateDeviceId(), force = false) }
    }

    override suspend fun syncUserDeviceToFirestore(user: AuthUser, deviceId: String, force: Boolean) {
        syncAuthDeviceToFirestore(context, prefs, syncCache, firestoreLazy.get(), user, deviceId, force)
    }

    override suspend fun signInWithGoogle(host: AuthUiHost): AppResult<AuthUser> {
        val activityContext = (host as? AndroidAuthUiHost)?.context
            ?: return AppResult.Failure(AppError.AuthError(AuthErrorCodes.CONFIG_ERROR, "Missing activity host"))
        if (!AuthConfig.isConfigured) {
            return AppResult.Failure(AppError.AuthError(AuthErrorCodes.CONFIG_ERROR, "Web client ID is not configured"))
        }
        if (!AuthNetworkProbe.hasInternetCapability(activityContext)) {
            Log.w(TAG, "Google sign-in failed (${AuthErrorCodes.NETWORK}, offline)")
            return AppResult.Failure(AppError.NetworkError(AuthErrorCodes.NETWORK, "Network connection unavailable"))
        }

        val credentialManager = CredentialManager.create(activityContext)
        val firebaseAuth = firebaseAuthLazy.get()

        return try {
            val credential = fetchGoogleCredentialWithFallback { kind ->
                val option = when (kind) {
                    GoogleSignInOptionKind.GOOGLE_ID -> GetGoogleIdOption.Builder()
                        .setFilterByAuthorizedAccounts(false)
                        .setServerClientId(AuthConfig.GOOGLE_WEB_CLIENT_ID)
                        .setAutoSelectEnabled(false)
                        .build()
                    GoogleSignInOptionKind.SIGN_IN_WITH_GOOGLE ->
                        GetSignInWithGoogleOption.Builder(AuthConfig.GOOGLE_WEB_CLIENT_ID).build()
                }
                val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
                credentialManager.getCredential(context = activityContext, request = request).credential
            }
            if (credential !is CustomCredential ||
                credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                return AppResult.Failure(AppError.AuthError(AuthErrorCodes.INVALID_CREDENTIAL, "Unsupported credential type"))
            }

            val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
            startupReconcileJob?.cancel()
            isInteractiveAuthInFlight = true
            val user = try {
                val firebaseUser = firebaseAuth.signInWithCredential(firebaseCred).await().user
                    ?: return AppResult.Failure(AppError.AuthError(AuthErrorCodes.INVALID_CREDENTIAL, "Firebase user missing"))
                val resolvedEmail = firebaseUser.email ?: googleCred.id.takeIf { it.contains("@") }
                val signedInUser = AuthUser(
                    id = firebaseUser.uid,
                    displayName = firebaseUser.displayName ?: googleCred.displayName,
                    email = resolvedEmail,
                    photoUrl = firebaseUser.photoUrl?.toString() ?: googleCred.profilePictureUri?.toString()
                )
                authStateMutex.withLock {
                    _authGateMessage.value = null
                    prefs.saveAuthUser(signedInUser)
                }
                signedInUser
            } finally {
                isInteractiveAuthInFlight = false
            }

            val deviceId = prefs.getOrCreateDeviceId()
            authScope.launch { syncUserDeviceToFirestore(user, deviceId, force = true) }
            Log.i(TAG, "Google sign-in succeeded for dev=${LogPrivacy.deviceRef(deviceId)}")
            AppResult.Success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            val mapped = if (
                e !is GetCredentialCancellationException &&
                !AuthNetworkProbe.hasInternetCapability(activityContext)
            ) {
                AppError.NetworkError(AuthErrorCodes.NETWORK, "Network connection unavailable", e)
            } else {
                AuthErrorMapper.mapSignInError(e)
            }
            if (AuthErrorMapper.isRevokedOrDisabled(e)) {
                authStateMutex.withLock { handleRevokedOrDisabledLocked(activityContext, firebaseAuth) }
            }
            Log.w(TAG, "Google sign-in failed (${mapped.code}, ${e.javaClass.simpleName})")
            AppResult.Failure(mapped)
        }
    }

    override fun clearAuthGateMessage() {
        _authGateMessage.value = null
    }

    override fun isSignOutLocked(): Boolean = getSignOutLockReason() != null

    override fun getSignOutLockReason(): String? {
        val sessionActive = runCatching { sessionBlockManagerProvider.get().isSessionCurrentlyActive() }.getOrDefault(false)
        if (sessionActive) return "Cannot log out while an active Focus Session is in progress."

        if (prefs.syncUninstallProtectionEnabled) {
            val remainingDays = prefs.getTimedUninstallProtectionRemainingDays()
            return if (remainingDays > 0) {
                val days = remainingDays.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                val daysText = context.resources.getQuantityString(R.plurals.timed_lock_days_remaining, days, days)
                "Cannot log out while Uninstall Protection is active ($daysText in timed lock). Complete challenge to turn it off first."
            } else {
                "Cannot log out while Uninstall Protection is active. Complete challenge to turn it off first."
            }
        }

        val isPartnerActive = runCatching { partnershipRepositoryProvider.get().isFastPartnershipActive() }.getOrDefault(false)
        if (isPartnerActive) return "Cannot log out while an Accountability Partner is actively linked."

        return null
    }

    override suspend fun signOut(host: AuthUiHost): AppResult<Unit> {
        val lockReason = getSignOutLockReason()
        if (lockReason != null) {
            Log.w(TAG, "Sign out blocked by Anti-Tamper Shield")
            return AppResult.Failure(AppError.AuthError(AuthErrorCodes.SIGN_OUT_LOCKED, lockReason))
        }

        startupReconcileJob?.cancel()
        val activityContext = (host as? AndroidAuthUiHost)?.context ?: context
        val deviceId = prefs.getOrCreateDeviceId()
        markAuthDeviceOffline(firestoreLazy.get(), deviceId)

        isInteractiveAuthInFlight = true
        try {
            clearCredentialStateSafe(activityContext)
            authStateMutex.withLock {
                firebaseAuthLazy.get().signOut()
                prefs.clearAuthUser()
                _authGateMessage.value = null
            }
        } finally {
            isInteractiveAuthInFlight = false
        }
        Log.i(TAG, "Signed out for dev=${LogPrivacy.deviceRef(deviceId)}")
        return AppResult.Success(Unit)
    }

    private suspend fun handleRevokedOrDisabledLocked(hostContext: Context, firebaseAuth: FirebaseAuth) {
        isInteractiveAuthInFlight = true
        try {
            _authGateMessage.value = AuthGateMessage.SESSION_REVOKED_OR_DISABLED
            clearCredentialStateSafe(hostContext)
            firebaseAuth.signOut()
            prefs.clearAuthUser()
        } finally {
            isInteractiveAuthInFlight = false
        }
    }
}
