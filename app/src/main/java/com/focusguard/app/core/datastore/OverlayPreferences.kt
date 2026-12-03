package com.focusguard.app.core.datastore

import android.os.Build
import androidx.datastore.preferences.core.edit
import com.focusguard.app.domain.model.QuoteCategory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OverlayPreferences @Inject constructor(
    private val core: PreferencesCore
) {
    private val dataStore = core.dataStore
    private val unlockedData = core.unlockedData
    private val syncPrefs get() = core.syncPrefs

    val overlayWallpaperPath: Flow<String> = unlockedData.map {
        it[PreferenceKeys.OVERLAY_WALLPAPER_PATH] ?: ""
    }

    val overlayPresetId: Flow<Int> = unlockedData.map {
        it[PreferenceKeys.OVERLAY_PRESET_ID] ?: 0
    }

    val overlayDimAlpha: Flow<Float> = unlockedData.map {
        it[PreferenceKeys.OVERLAY_DIM_ALPHA] ?: 0.55f
    }

    val customBlockMessage: Flow<String> = unlockedData.map {
        it[PreferenceKeys.CUSTOM_BLOCK_MESSAGE] ?: ""
    }

    val showBlockMessage: Flow<Boolean> = unlockedData.map {
        it[PreferenceKeys.SHOW_BLOCK_MESSAGE] ?: true
    }

    val showBlockDetails: Flow<Boolean> = unlockedData.map {
        it[PreferenceKeys.SHOW_BLOCK_DETAILS] ?: true
    }

    val blockCountdownSeconds: Flow<Int> = unlockedData.map {
        it[PreferenceKeys.BLOCK_COUNTDOWN_SECONDS] ?: 5
    }

    val dailyQuotesEnabled: Flow<Boolean> = unlockedData.map {
        it[PreferenceKeys.DAILY_QUOTES_ENABLED] ?: false
    }

    val dailyQuotesCategory: Flow<String> = unlockedData.map {
        it[PreferenceKeys.DAILY_QUOTES_CATEGORY] ?: QuoteCategory.PRODUCTIVITY.id
    }

    val savedQuoteIds: Flow<Set<String>> = unlockedData.map {
        it[PreferenceKeys.SAVED_QUOTE_IDS] ?: emptySet()
    }

    // ── Synchronous 0ms RAM Snapshot Getters ──
    val syncCustomBlockMessage: String
        get() = syncPrefs.getString("custom_block_message", "") ?: ""

    val syncShowBlockMessage: Boolean
        get() = syncPrefs.getBoolean("show_block_message", true)

    val syncShowBlockDetails: Boolean
        get() = syncPrefs.getBoolean("show_block_details", true)

    val syncBlockCountdownSeconds: Int
        get() = syncPrefs.getInt("block_countdown_seconds", 5)

    val syncOverlayPresetId: Int
        get() = syncPrefs.getInt("overlay_preset_id", 0)

    val syncOverlayDimAlpha: Float
        get() = syncPrefs.getFloat("overlay_dim_alpha", 0.55f)

    val syncOverlayWallpaperPath: String
        get() = syncPrefs.getString("overlay_wallpaper_path", "") ?: ""

    val syncDailyQuotesEnabled: Boolean
        get() = syncPrefs.getBoolean("daily_quotes_enabled", false)

    val syncDailyQuotesCategory: String
        get() = syncPrefs.getString("daily_quotes_category", QuoteCategory.PRODUCTIVITY.id)
            ?: QuoteCategory.PRODUCTIVITY.id

    val syncSavedQuoteIds: Set<String>
        get() = syncPrefs.getStringSet("saved_quote_ids", emptySet())?.toSet() ?: emptySet()

    suspend fun setOverlayWallpaperPath(path: String) {
        syncPrefs.edit().putString("overlay_wallpaper_path", path).apply()
        dataStore.edit { it[PreferenceKeys.OVERLAY_WALLPAPER_PATH] = path }
    }

    suspend fun clearOverlayWallpaper() {
        syncPrefs.edit().remove("overlay_wallpaper_path").apply()
        dataStore.edit { it.remove(PreferenceKeys.OVERLAY_WALLPAPER_PATH) }
    }

    suspend fun setOverlayPresetId(id: Int) {
        syncPrefs.edit().putInt("overlay_preset_id", id).apply()
        dataStore.edit { it[PreferenceKeys.OVERLAY_PRESET_ID] = id }
    }

    suspend fun setOverlayDimAlpha(alpha: Float) {
        val clamped = alpha.coerceIn(0.10f, 0.95f)
        syncPrefs.edit().putFloat("overlay_dim_alpha", clamped).apply()
        dataStore.edit { it[PreferenceKeys.OVERLAY_DIM_ALPHA] = clamped }
    }

    suspend fun setCustomBlockMessage(message: String) {
        val trimmed = message.trim().take(120)
        syncPrefs.edit().putString("custom_block_message", trimmed).apply()
        dataStore.edit { it[PreferenceKeys.CUSTOM_BLOCK_MESSAGE] = trimmed }
    }

    suspend fun setShowBlockMessage(enabled: Boolean) {
        syncPrefs.edit().putBoolean("show_block_message", enabled).apply()
        dataStore.edit { it[PreferenceKeys.SHOW_BLOCK_MESSAGE] = enabled }
    }

    suspend fun setShowBlockDetails(enabled: Boolean) {
        syncPrefs.edit().putBoolean("show_block_details", enabled).apply()
        dataStore.edit { it[PreferenceKeys.SHOW_BLOCK_DETAILS] = enabled }
    }

    suspend fun setBlockCountdownSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(3, 30)
        syncPrefs.edit().putInt("block_countdown_seconds", clamped).apply()
        dataStore.edit { it[PreferenceKeys.BLOCK_COUNTDOWN_SECONDS] = clamped }
    }

    suspend fun setDailyQuotesEnabled(enabled: Boolean) {
        syncPrefs.edit().putBoolean("daily_quotes_enabled", enabled).apply()
        mirrorToDeCache { putBoolean("daily_quotes_enabled", enabled) }
        dataStore.edit { it[PreferenceKeys.DAILY_QUOTES_ENABLED] = enabled }
    }

    suspend fun setDailyQuotesCategory(categoryId: String) {
        val normalized = QuoteCategory.fromId(categoryId).id
        syncPrefs.edit().putString("daily_quotes_category", normalized).apply()
        mirrorToDeCache { putString("daily_quotes_category", normalized) }
        dataStore.edit { it[PreferenceKeys.DAILY_QUOTES_CATEGORY] = normalized }
    }

    suspend fun toggleSavedQuoteId(quoteId: String): Set<String> {
        if (!DirectBootStorage.isUserUnlocked(core.context)) return syncSavedQuoteIds
        var updatedSet: Set<String> = emptySet()
        dataStore.edit { prefs ->
            val current = prefs[PreferenceKeys.SAVED_QUOTE_IDS] ?: emptySet()
            updatedSet = if (quoteId in current) current - quoteId else current + quoteId
            prefs[PreferenceKeys.SAVED_QUOTE_IDS] = updatedSet
        }
        syncPrefs.edit().putStringSet("saved_quote_ids", updatedSet).apply()
        return updatedSet
    }

    suspend fun setSavedQuoteIds(quoteIds: Set<String>) {
        val sanitized = quoteIds.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        syncPrefs.edit().putStringSet("saved_quote_ids", sanitized).apply()
        dataStore.edit { it[PreferenceKeys.SAVED_QUOTE_IDS] = sanitized }
    }

    private fun mirrorToDeCache(block: android.content.SharedPreferences.Editor.() -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N || !DirectBootStorage.isUserUnlocked(core.context)) return
        try {
            DirectBootStorage.deCache(core.context).edit().apply(block).apply()
        } catch (_: Exception) {
            // DE cache mirror is best-effort; CE DataStore remains authoritative once unlocked.
        }
    }
}

