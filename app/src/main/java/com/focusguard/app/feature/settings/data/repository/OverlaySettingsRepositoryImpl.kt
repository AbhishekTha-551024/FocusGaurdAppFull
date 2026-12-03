package com.focusguard.app.feature.settings.data.repository

import com.focusguard.app.core.datastore.FocusGuardPreferences
import com.focusguard.app.core.di.IoDispatcher
import com.focusguard.app.domain.model.OverlayAppearance
import com.focusguard.app.domain.model.QuoteCategory
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OverlaySettingsRepositoryImpl @Inject constructor(
    private val prefs: FocusGuardPreferences,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    private val repoScope = CoroutineScope(SupervisorJob() + ioDispatcher)

    // ── Single Owner of In-Memory Overlay Caches ──
    private val cachedAppearance = AtomicReference(
        OverlayAppearance(
            dailyQuotesEnabled = prefs.syncDailyQuotesEnabled,
            dailyQuotesCategory = QuoteCategory.fromId(prefs.syncDailyQuotesCategory)
        )
    )
    private val cachedBlockCountdownSeconds = AtomicInteger(5)
    private val cachedSavedQuoteIds = AtomicReference<Set<String>>(emptySet())

    init {
        repoScope.launch {
            prefs.customBlockMessage.collect { msg ->
                cachedAppearance.updateAndGet { it.copy(customMessage = msg.takeIf(String::isNotBlank)) }
            }
        }
        repoScope.launch {
            prefs.blockCountdownSeconds.collect { sec ->
                cachedBlockCountdownSeconds.set(sec)
            }
        }
        repoScope.launch {
            prefs.overlayPresetId.collect { id ->
                cachedAppearance.updateAndGet { it.copy(presetId = id) }
            }
        }
        repoScope.launch {
            prefs.overlayDimAlpha.collect { dim ->
                cachedAppearance.updateAndGet { it.copy(dimAlpha = dim) }
            }
        }
        repoScope.launch {
            prefs.overlayWallpaperPath.collect { path ->
                cachedAppearance.updateAndGet { it.copy(wallpaperPath = path.takeIf(String::isNotBlank)) }
            }
        }
        repoScope.launch {
            prefs.showBlockMessage.collect { show ->
                cachedAppearance.updateAndGet { it.copy(showMessage = show) }
            }
        }
        repoScope.launch {
            prefs.showBlockDetails.collect { show ->
                cachedAppearance.updateAndGet { it.copy(showDetails = show) }
            }
        }
        repoScope.launch {
            prefs.dailyQuotesEnabled.collect { enabled ->
                cachedAppearance.updateAndGet { it.copy(dailyQuotesEnabled = enabled) }
            }
        }
        repoScope.launch {
            prefs.dailyQuotesCategory.collect { catId ->
                cachedAppearance.updateAndGet { it.copy(dailyQuotesCategory = QuoteCategory.fromId(catId)) }
            }
        }
        repoScope.launch {
            prefs.savedQuoteIds.collect { ids ->
                cachedSavedQuoteIds.set(ids)
            }
        }
    }

    // ── Fast In-Memory Checks (< 0.01ms Hot Path for Accessibility Overlay) ──
    fun getFastOverlayPresetId(): Int = cachedAppearance.get().presetId
    fun getFastOverlayDimAlpha(): Float = cachedAppearance.get().dimAlpha
    fun getFastOverlayWallpaperPath(): String = cachedAppearance.get().wallpaperPath.orEmpty()
    fun getFastCustomBlockMessage(): String = cachedAppearance.get().customMessage.orEmpty()
    fun getFastBlockCountdownSeconds(): Int = cachedBlockCountdownSeconds.get()
    fun getFastShowBlockMessage(): Boolean = cachedAppearance.get().showMessage
    fun getFastShowBlockDetails(): Boolean = cachedAppearance.get().showDetails
    fun getFastSavedQuoteIds(): Set<String> = cachedSavedQuoteIds.get()

    fun getOverlayAppearance(): OverlayAppearance = cachedAppearance.get()

    // ── Flows ──
    val overlayWallpaperPath: Flow<String> get() = prefs.overlayWallpaperPath
    val overlayPresetId: Flow<Int> get() = prefs.overlayPresetId
    val overlayDimAlpha: Flow<Float> get() = prefs.overlayDimAlpha
    val customBlockMessage: Flow<String> get() = prefs.customBlockMessage
    val blockCountdownSeconds: Flow<Int> get() = prefs.blockCountdownSeconds
    val showBlockMessage: Flow<Boolean> get() = prefs.showBlockMessage
    val showBlockDetails: Flow<Boolean> get() = prefs.showBlockDetails
    val dailyQuotesEnabled: Flow<Boolean> get() = prefs.dailyQuotesEnabled
    val dailyQuotesCategory: Flow<String> get() = prefs.dailyQuotesCategory
    val savedQuoteIds: Flow<Set<String>> get() = prefs.savedQuoteIds

    // ── Mutations ──
    suspend fun setOverlayWallpaperPath(path: String) {
        prefs.setOverlayWallpaperPath(path)
        cachedAppearance.updateAndGet { it.copy(wallpaperPath = path.takeIf(String::isNotBlank)) }
    }

    suspend fun setOverlayPresetId(id: Int) {
        prefs.setOverlayPresetId(id)
        cachedAppearance.updateAndGet { it.copy(presetId = id) }
    }

    suspend fun setOverlayDimAlpha(alpha: Float) {
        prefs.setOverlayDimAlpha(alpha)
        cachedAppearance.updateAndGet { it.copy(dimAlpha = alpha) }
    }

    suspend fun setShowBlockMessage(enabled: Boolean) {
        prefs.setShowBlockMessage(enabled)
        cachedAppearance.updateAndGet { it.copy(showMessage = enabled) }
    }

    suspend fun setShowBlockDetails(enabled: Boolean) {
        prefs.setShowBlockDetails(enabled)
        cachedAppearance.updateAndGet { it.copy(showDetails = enabled) }
    }

    suspend fun clearOverlayWallpaper() {
        prefs.clearOverlayWallpaper()
        cachedAppearance.updateAndGet { it.copy(wallpaperPath = null) }
    }

    suspend fun setCustomBlockMessage(message: String) {
        prefs.setCustomBlockMessage(message)
        cachedAppearance.updateAndGet { it.copy(customMessage = message.takeIf(String::isNotBlank)) }
    }

    suspend fun setBlockCountdownSeconds(seconds: Int) {
        prefs.setBlockCountdownSeconds(seconds)
        cachedBlockCountdownSeconds.set(seconds)
    }

    suspend fun setDailyQuotesEnabled(enabled: Boolean) {
        prefs.setDailyQuotesEnabled(enabled)
        cachedAppearance.updateAndGet { it.copy(dailyQuotesEnabled = enabled) }
    }

    suspend fun setDailyQuotesCategory(category: QuoteCategory) {
        prefs.setDailyQuotesCategory(category.id)
        cachedAppearance.updateAndGet { it.copy(dailyQuotesCategory = category) }
    }

    suspend fun toggleSavedQuoteId(quoteId: String): Set<String> {
        val updated = prefs.toggleSavedQuoteId(quoteId)
        cachedSavedQuoteIds.set(updated)
        return updated
    }
}

