package com.focusguard.app.core.datastore

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persists user-configurable sensory and appearance preferences (tactile haptics,
 * subtle UI sounds, and optional AMOLED #000000 canvas mode).
 */
@Singleton
class DesignPreferences @Inject constructor(
    private val core: PreferencesCore
) {
    private object Keys {
        val DIAL_HAPTICS_ENABLED = booleanPreferencesKey("dial_haptics_enabled")
        val DIAL_SOUND_ENABLED = booleanPreferencesKey("dial_sound_enabled")
        val AMOLED_DARK_ENABLED = booleanPreferencesKey("amoled_dark_enabled")
    }

    init {
        core.prefScope.launch {
            core.dataStore.data.collect { prefs ->
                val editor = (DirectBootStorage.ceCacheOrNull(core.context) ?: return@collect).edit()
                prefs[Keys.DIAL_HAPTICS_ENABLED]?.let { editor.putBoolean("dial_haptics_enabled", it) }
                prefs[Keys.DIAL_SOUND_ENABLED]?.let { editor.putBoolean("dial_sound_enabled", it) }
                prefs[Keys.AMOLED_DARK_ENABLED]?.let { editor.putBoolean("amoled_dark_enabled", it) }
                editor.apply()
            }
        }
    }

    val dialHapticsEnabled: Flow<Boolean> = core.dataStore.data.map {
        it[Keys.DIAL_HAPTICS_ENABLED] ?: true
    }

    val dialSoundEnabled: Flow<Boolean> = core.dataStore.data.map {
        it[Keys.DIAL_SOUND_ENABLED] ?: true
    }

    val amoledDarkEnabled: Flow<Boolean> = core.dataStore.data.map {
        it[Keys.AMOLED_DARK_ENABLED] ?: false
    }

    val syncDialHapticsEnabled: Boolean
        get() = core.syncPrefs.getBoolean("dial_haptics_enabled", true)

    val syncDialSoundEnabled: Boolean
        get() = core.syncPrefs.getBoolean("dial_sound_enabled", true)

    val syncAmoledDarkEnabled: Boolean
        get() = core.syncPrefs.getBoolean("amoled_dark_enabled", false)

    suspend fun setDialHapticsEnabled(enabled: Boolean) {
        core.syncPrefs.edit().putBoolean("dial_haptics_enabled", enabled).apply()
        core.dataStore.edit { it[Keys.DIAL_HAPTICS_ENABLED] = enabled }
    }

    suspend fun setDialSoundEnabled(enabled: Boolean) {
        core.syncPrefs.edit().putBoolean("dial_sound_enabled", enabled).apply()
        core.dataStore.edit { it[Keys.DIAL_SOUND_ENABLED] = enabled }
    }

    suspend fun setAmoledDarkEnabled(enabled: Boolean) {
        core.syncPrefs.edit().putBoolean("amoled_dark_enabled", enabled).apply()
        core.dataStore.edit { it[Keys.AMOLED_DARK_ENABLED] = enabled }
    }
}
