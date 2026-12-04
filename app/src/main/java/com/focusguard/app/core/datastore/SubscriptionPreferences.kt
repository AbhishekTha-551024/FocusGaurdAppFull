package com.focusguard.app.core.datastore

import android.content.SharedPreferences
import android.os.Build
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

internal const val KEY_IS_PRO_ACTIVE = "is_pro_active"
internal const val KEY_DEBUG_PRO_OVERRIDE = "debug_pro_override"

/**
 * Persists subscription entitlement state in DataStore (CE) and mirrors `is_pro_active`
 * to `focusguard_de_cache` (DE) so Pro protections and customized overlays survive
 * offline launches and Direct Boot restarts.
 */
interface SubscriptionStore {
    val isProActiveFlow: Flow<Boolean>
    val syncIsProActive: Boolean
    val syncDebugOverride: Boolean?
    suspend fun setProActive(active: Boolean)
    suspend fun setDebugOverride(override: Boolean?)
}

@Singleton
class SubscriptionPreferences @Inject constructor(
    private val core: PreferencesCore
) : SubscriptionStore {
    private val dataStore = core.dataStore
    private val unlockedData = core.unlockedData
    private val syncPrefs get() = core.syncPrefs

    override val isProActiveFlow: Flow<Boolean> = unlockedData.map {
        it[PreferenceKeys.IS_PRO_ACTIVE] ?: false
    }

    override val syncIsProActive: Boolean
        get() = DirectBootStorage.readCache(core.context).getBoolean(KEY_IS_PRO_ACTIVE, false)

    override val syncDebugOverride: Boolean?
        get() = when (DirectBootStorage.readCache(core.context).getString(KEY_DEBUG_PRO_OVERRIDE, null)) {
            "true" -> true
            "false" -> false
            else -> null
        }

    override suspend fun setProActive(active: Boolean) {
        DirectBootStorage.ceCacheOrNull(core.context)?.edit()?.putBoolean(KEY_IS_PRO_ACTIVE, active)?.apply()
        mirrorToDeCache { putBoolean(KEY_IS_PRO_ACTIVE, active) }
        if (DirectBootStorage.isUserUnlocked(core.context)) {
            dataStore.edit { it[PreferenceKeys.IS_PRO_ACTIVE] = active }
        }
    }

    override suspend fun setDebugOverride(override: Boolean?) {
        val encoded = when (override) {
            true -> "true"
            false -> "false"
            null -> null
        }
        DirectBootStorage.ceCacheOrNull(core.context)?.edit()?.apply {
            if (encoded == null) remove(KEY_DEBUG_PRO_OVERRIDE) else putString(KEY_DEBUG_PRO_OVERRIDE, encoded)
        }?.apply()
        mirrorToDeCache {
            if (encoded == null) remove(KEY_DEBUG_PRO_OVERRIDE) else putString(KEY_DEBUG_PRO_OVERRIDE, encoded)
        }
        if (DirectBootStorage.isUserUnlocked(core.context)) {
            dataStore.edit { prefs ->
                if (encoded == null) prefs.remove(PreferenceKeys.DEBUG_PRO_OVERRIDE)
                else prefs[PreferenceKeys.DEBUG_PRO_OVERRIDE] = encoded
            }
        }
    }

    private fun mirrorToDeCache(block: SharedPreferences.Editor.() -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N || !DirectBootStorage.isUserUnlocked(core.context)) return
        try {
            DirectBootStorage.deCache(core.context).edit().apply(block).apply()
        } catch (_: Exception) {
            // DE mirror is best-effort; CE DataStore remains authoritative once unlocked.
        }
    }
}
