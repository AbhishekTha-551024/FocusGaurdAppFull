package com.focusguard.app.feature.auth.data.repository

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import com.focusguard.app.core.common.privacy.LogPrivacy
import com.focusguard.app.core.datastore.FocusGuardPreferences
import com.focusguard.app.core.model.AuthUser
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

private const val TAG = "AuthRepo"
private const val FIRESTORE_SYNC_TIMEOUT_MS = 8_000L
private const val SIGN_OUT_FIRESTORE_TIMEOUT_MS = 2_000L
private const val COLD_START_SYNC_THROTTLE_MS = 6 * 3_600_000L

internal suspend fun syncAuthDeviceToFirestore(
    context: Context,
    prefs: FocusGuardPreferences,
    syncCache: SharedPreferences,
    firestore: FirebaseFirestore,
    user: AuthUser,
    deviceId: String,
    force: Boolean
) {
    val userEmail = user.email?.trim()?.lowercase()
    if (userEmail.isNullOrBlank() || !userEmail.contains("@")) return

    val now = System.currentTimeMillis()
    val lastSync = syncCache.getLong("last_device_sync_time", 0L)
    if (!force && (now - lastSync < COLD_START_SYNC_THROTTLE_MS)) return

    try {
        val appVersion = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.0"
        }.getOrDefault("1.0.0")
        val userMap = hashMapOf(
            "uid" to user.id,
            "email" to userEmail,
            "displayName" to (user.displayName ?: ""),
            "photoUrl" to (user.photoUrl ?: ""),
            "deviceId" to deviceId,
            "deviceModel" to "${Build.MANUFACTURER} ${Build.MODEL}",
            "androidVersion" to Build.VERSION.RELEASE,
            "appVersion" to appVersion,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val deviceDoc = hashMapOf<String, Any>(
            "id" to deviceId,
            "deviceId" to deviceId,
            "model" to "${Build.MANUFACTURER} ${Build.MODEL}",
            "osVersion" to "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            "appVersion" to appVersion,
            "isOnline" to true,
            "primaryEmail" to userEmail,
            "lastActive" to FieldValue.serverTimestamp(),
            "linkedEmails" to FieldValue.arrayUnion(userEmail),
            "uninstallProtection" to prefs.syncUninstallProtectionEnabled,
            "blockedAppsCount" to prefs.syncBlockedAppsCount,
            "blockedKeywordsCount" to prefs.syncBlockedKeywordsCount,
            "timedLockDays" to prefs.getTimedUninstallProtectionRemainingDays()
        )
        val synced = withTimeoutOrNull(FIRESTORE_SYNC_TIMEOUT_MS) {
            firestore.collection("users").document(user.id).set(userMap, SetOptions.merge()).await()
            firestore.collection("users_by_email").document(userEmail).set(userMap, SetOptions.merge()).await()
            firestore.collection("devices").document(deviceId).set(deviceDoc, SetOptions.merge()).await()
            true
        } ?: false
        if (synced) {
            syncCache.edit().putLong("last_device_sync_time", now).apply()
            Log.i(TAG, "Synced user=${LogPrivacy.emailRef(userEmail)} dev=${LogPrivacy.deviceRef(deviceId)}")
        } else {
            Log.d(TAG, "Firestore sync timed out for dev=${LogPrivacy.deviceRef(deviceId)}")
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Firestore sync failed (${e.javaClass.simpleName})")
    }
}

internal suspend fun markAuthDeviceOffline(
    firestore: FirebaseFirestore,
    deviceId: String
) {
    withTimeoutOrNull(SIGN_OUT_FIRESTORE_TIMEOUT_MS) {
        runCatching {
            firestore.collection("devices").document(deviceId)
                .update(mapOf("isOnline" to false, "lastActive" to FieldValue.serverTimestamp()))
                .await()
        }
    }
}

internal suspend fun clearCredentialStateSafe(hostContext: Context) {
    runCatching {
        CredentialManager.create(hostContext).clearCredentialState(ClearCredentialStateRequest())
    }.onFailure { e ->
        Log.d(TAG, "clearCredentialState skipped (${e.javaClass.simpleName})")
    }
}

internal fun FirebaseUser.toAuthUser(fallback: AuthUser?): AuthUser {
    val cached = fallback?.takeIf { it.id == uid }
    return AuthUser(
        id = uid,
        displayName = displayName ?: cached?.displayName,
        email = email ?: cached?.email,
        photoUrl = photoUrl?.toString() ?: cached?.photoUrl
    )
}
