package com.focusguard.app.overlay.manager

import com.focusguard.app.core.di.IoDispatcher
import com.focusguard.app.data.repository.QuotesRepository
import com.focusguard.app.domain.model.OverlayAppearance
import com.focusguard.app.feature.settings.data.repository.OverlaySettingsRepositoryImpl
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Resolves fresh non-repeating Daily Quotes for block overlays and persists
 * bookmark toggles off the accessibility/main thread with safe exception handling.
 */
@Singleton
class OverlayQuoteResolver @Inject constructor(
    private val overlaySettingsRepository: OverlaySettingsRepositoryImpl,
    private val quotesRepository: QuotesRepository,
    @IoDispatcher ioDispatcher: CoroutineDispatcher
) {
    private val ioScope = CoroutineScope(
        SupervisorJob() + ioDispatcher + CoroutineExceptionHandler { _, _ -> }
    )

    fun resolveAppearance(presetId: Int, dimAlpha: Float): OverlayAppearance {
        val base = overlaySettingsRepository.getOverlayAppearance()
        if (!base.dailyQuotesEnabled) {
            return base.copy(presetId = presetId, dimAlpha = dimAlpha)
        }
        val savedIds = overlaySettingsRepository.getFastSavedQuoteIds()
        val quote = quotesRepository.pickNextQuote(base.dailyQuotesCategory, savedIds)
        return base.copy(
            presetId = presetId,
            dimAlpha = dimAlpha,
            dailyQuote = quote,
            isDailyQuoteSaved = quote.id in savedIds
        )
    }

    fun toggleBookmark(quoteId: String, stateFlow: MutableStateFlow<ActiveBlockOverlayState?>) {
        val current = stateFlow.value ?: return
        val currentAppearance = current.model.appearance
        if (currentAppearance.dailyQuote?.id == quoteId) {
            val toggled = !currentAppearance.isDailyQuoteSaved
            stateFlow.value = current.copy(
                model = current.model.copy(appearance = currentAppearance.copy(isDailyQuoteSaved = toggled))
            )
        }
        ioScope.launch {
            overlaySettingsRepository.toggleSavedQuoteId(quoteId)
        }
    }
}
