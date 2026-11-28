package com.focusguard.app.core.datastore

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.focusguard.app.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persists user-configurable sensory and visual preferences (tactile haptics, UI sounds,
 * ThemeMode, and read notice tracking) with synchronous SharedPreferences mirrors for
 * zero-flash first-frame painting across Activities and Accessibility overlays.
 */
@Singleton
class DesignPreferences @Inject constructor(
    private val core: PreferencesCore
) {
    private object Keys {
        val DIAL_HAPTICS_ENABLED = booleanPreferencesKey("dial_haptics_enabled")
        val DIAL_SOUND_ENABLED = booleanPreferencesKey("dial_sound_enabled")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LAST_READ_NOTICE_VERSION = stringPreferencesKey("last_read_notice_version")
    }

    init {
        core.prefScope.launch {
            core.dataStore.data.collect { prefs ->
                val editor = (DirectBootStorage.ceCacheOrNull(core.context) ?: return@collect).edit()
                prefs[Keys.DIAL_HAPTICS_ENABLED]?.let { editor.putBoolean("dial_haptics_enabled", it) }
                prefs[Keys.DIAL_SOUND_ENABLED]?.let { editor.putBoolean("dial_sound_enabled", it) }
                prefs[Keys.THEME_MODE]?.let { editor.putString("theme_mode", it) }
                prefs[Keys.LAST_READ_NOTICE_VERSION]?.let { editor.putString("last_read_notice_version", it) }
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

    val themeMode: Flow<ThemeMode> = core.dataStore.data.map {
        ThemeMode.fromStorageKey(it[Keys.THEME_MODE])
    }

    val lastReadNoticeVersion: Flow<String> = core.dataStore.data.map {
        it[Keys.LAST_READ_NOTICE_VERSION] ?: ""
    }

    val syncDialHapticsEnabled: Boolean
        get() = core.syncPrefs.getBoolean("dial_haptics_enabled", true)

    val syncDialSoundEnabled: Boolean
        get() = core.syncPrefs.getBoolean("dial_sound_enabled", true)

    val syncThemeMode: ThemeMode
        get() = ThemeMode.fromStorageKey(core.syncPrefs.getString("theme_mode", null))

    val syncLastReadNoticeVersion: String
        get() = core.syncPrefs.getString("last_read_notice_version", "") ?: ""

    suspend fun setDialHapticsEnabled(enabled: Boolean) {
        core.syncPrefs.edit().putBoolean("dial_haptics_enabled", enabled).apply()
        core.dataStore.edit { it[Keys.DIAL_HAPTICS_ENABLED] = enabled }
    }

    suspend fun setDialSoundEnabled(enabled: Boolean) {
        core.syncPrefs.edit().putBoolean("dial_sound_enabled", enabled).apply()
        core.dataStore.edit { it[Keys.DIAL_SOUND_ENABLED] = enabled }
    }

    fun writeThemeModeSync(mode: ThemeMode) {
        core.syncPrefs.edit().putString("theme_mode", mode.storageKey).apply()
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        writeThemeModeSync(mode)
        core.dataStore.edit { it[Keys.THEME_MODE] = mode.storageKey }
    }

    suspend fun setLastReadNoticeVersion(version: String) {
        core.syncPrefs.edit().putString("last_read_notice_version", version).apply()
        core.dataStore.edit { it[Keys.LAST_READ_NOTICE_VERSION] = version }
    }
}
