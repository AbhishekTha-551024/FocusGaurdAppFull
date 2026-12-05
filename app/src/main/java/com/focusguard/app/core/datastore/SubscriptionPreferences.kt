package com.focusguard.app.core.datastore

import android.content.SharedPreferences
import android.os.Build
import android.util.Log
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

internal const val KEY_IS_PRO_ACTIVE = "is_pro_active"

/**
 * Persists subscription entitlement state in DataStore (CE) and mirrors `is_pro_active`
 * to `focusguard_de_cache` (DE) so Pro protections survive offline launches and Direct Boot restarts.
 */
interface SubscriptionStore {
    val isProActiveFlow: Flow<Boolean>
    val syncIsProActive: Boolean
    suspend fun setProActive(active: Boolean)
}

@Singleton
class SubscriptionPreferences @Inject constructor(
    private val core: PreferencesCore
) : SubscriptionStore {
    private val dataStore = core.dataStore
    private val unlockedData = core.unlockedData

    override val isProActiveFlow: Flow<Boolean> = unlockedData.map {
        it[PreferenceKeys.IS_PRO_ACTIVE] ?: false
    }

    override val syncIsProActive: Boolean
        get() = DirectBootStorage.readCache(core.context).getBoolean(KEY_IS_PRO_ACTIVE, false)

    override suspend fun setProActive(active: Boolean) {
        DirectBootStorage.ceCacheOrNull(core.context)?.edit()?.putBoolean(KEY_IS_PRO_ACTIVE, active)?.apply()
        mirrorToDeCache { putBoolean(KEY_IS_PRO_ACTIVE, active) }
        if (DirectBootStorage.isUserUnlocked(core.context)) {
            dataStore.edit { it[PreferenceKeys.IS_PRO_ACTIVE] = active }
        }
    }

    private fun mirrorToDeCache(block: SharedPreferences.Editor.() -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N || !DirectBootStorage.isUserUnlocked(core.context)) return
        try {
            DirectBootStorage.deCache(core.context).edit().apply(block).apply()
        } catch (e: Exception) {
            // DE mirror is best-effort; CE DataStore remains authoritative once unlocked.
            Log.w("FG:SubscriptionPrefs", "DE cache mirror failed: ${e.javaClass.simpleName}")
        }
    }
}
