package com.focusguard.app.blockers

import com.focusguard.app.BuildConfig
import com.focusguard.app.domain.usecase.AdultScreenDecision
import com.focusguard.app.domain.usecase.AdultScreenSurface
import com.focusguard.app.domain.usecase.EvaluateAdultContentUseCase
import com.focusguard.app.service.vpn.AdultDomainRegistry
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Privacy-preserving facade for Adult Content L2 (Browser URLs/wrappers), L3 (System-wide search,
 * autocomplete, voice inputs), and L4 (Screen text). Delegates to pure Kotlin [EvaluateAdultContentUseCase].
 * Never logs, persists, or returns raw matched text.
 */
@Singleton
class AdultContentShield @Inject constructor(
    domainRegistry: AdultDomainRegistry
) {
    private val evaluator = EvaluateAdultContentUseCase(
        domainTrie = domainRegistry.trie,
        blockedTokenHashes = domainRegistry.profile.tokenHashes,
        collapsedPhraseHashes = domainRegistry.profile.collapsedPhraseHashes
    )

    data class Violation(
        val category: String,
        val ruleCode: String,
        val reason: String
    )

    fun evaluate(
        rawInput: String,
        surface: AdultScreenSurface = AdultScreenSurface.BROWSER_URL
    ): AdultScreenDecision = evaluator.evaluate(
        rawInput = rawInput,
        surface = surface,
        isDebugBuild = BuildConfig.DEBUG
    )

    fun checkViolation(
        rawInput: String,
        surface: AdultScreenSurface = AdultScreenSurface.BROWSER_URL
    ): Violation? {
        val decision = evaluate(rawInput, surface)
        if (!decision.blocked) return null
        return Violation(
            category = decision.category,
            ruleCode = decision.ruleCode,
            reason = "Content blocked by FocusGuard Adult Shield (${decision.ruleCode}) to protect your focus."
        )
    }
}
