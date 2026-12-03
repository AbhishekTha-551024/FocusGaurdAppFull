package com.focusguard.app.feature.settings.application

import android.net.Uri
import com.focusguard.app.data.repository.FocusGuardRepository
import com.focusguard.app.domain.model.BlockReason
import com.focusguard.app.domain.model.QuoteCategory
import com.focusguard.app.overlay.manager.BlockOverlayManager
import com.focusguard.app.overlay.manager.BlockOverlayRequest
import com.focusguard.app.overlay.wallpaper.OverlayWallpaperManager
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsOverlayUseCase @Inject constructor(
    private val repository: FocusGuardRepository,
    private val wallpaperManager: OverlayWallpaperManager,
    private val overlayManager: BlockOverlayManager
) {
    val wallpaperSnapshot = wallpaperManager.wallpaperSnapshot
    val wallpaperError = wallpaperManager.lastError

    fun clearWallpaperError() = wallpaperManager.clearError()

    suspend fun saveWallpaper(uri: Uri): String? {
        val path = wallpaperManager.saveFromUri(uri)
        if (path != null) {
            repository.setOverlayWallpaperPath(path)
        }
        return path
    }

    suspend fun clearWallpaper() {
        wallpaperManager.clearWallpaper()
        repository.setOverlayWallpaperPath("")
    }

    suspend fun setPreset(id: Int) = repository.setOverlayPresetId(id)

    suspend fun setDimAlpha(alpha: Float) = repository.setOverlayDimAlpha(alpha)

    suspend fun setShowBlockMessage(enabled: Boolean) = repository.setShowBlockMessage(enabled)

    suspend fun setShowBlockDetails(enabled: Boolean) = repository.setShowBlockDetails(enabled)

    suspend fun setCustomBlockMessage(message: String) {
        val clean = message.trim()
        if (clean.isNotEmpty()) {
            when (val validation = com.focusguard.app.domain.policy.OverlayMessagePolicy.validate(clean)) {
                is com.focusguard.app.domain.policy.OverlayMessagePolicy.Result.TooShort ->
                    throw IllegalArgumentException("Message must be at least ${validation.min} characters")
                is com.focusguard.app.domain.policy.OverlayMessagePolicy.Result.TooLong ->
                    throw IllegalArgumentException("Message cannot exceed ${validation.max} characters")
                com.focusguard.app.domain.policy.OverlayMessagePolicy.Result.Blank,
                com.focusguard.app.domain.policy.OverlayMessagePolicy.Result.Valid -> { /* valid */ }
            }
        }
        repository.setCustomBlockMessage(clean)
    }

    suspend fun setBlockCountdownSeconds(seconds: Int) = repository.setBlockCountdownSeconds(seconds)

    suspend fun setDailyQuotesEnabled(enabled: Boolean) = repository.setDailyQuotesEnabled(enabled)

    suspend fun setDailyQuotesCategory(category: QuoteCategory) = repository.setDailyQuotesCategory(category)

    fun previewOverlay(
        presetId: Int,
        dimAlpha: Float,
        countdownSeconds: Int,
        customMessage: String
    ) {
        overlayManager.currentPresetId = presetId
        overlayManager.currentDimAlpha = dimAlpha
        overlayManager.showOverlay(
            BlockOverlayRequest(
                reason = BlockReason.OverlayPreview,
                durationSeconds = countdownSeconds,
                customMessage = customMessage.takeIf { it.isNotBlank() },
                sendHomeOnDismiss = false
            )
        )
    }
}
