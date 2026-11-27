package com.focusguard.app.domain.usecase

import com.focusguard.app.domain.model.DomainMatchCategory
import com.focusguard.app.domain.model.DomainSuffixTrie
import com.focusguard.app.domain.model.SearchNormalizer
import java.util.Locale

enum class AdultScreenSurface {
    BROWSER_URL,
    BROWSER_TITLE,
    BROWSER_PAGE_TEXT,
    SEARCH_BOX,
    YOUTUBE_METADATA,
    AUTOCOMPLETE_OR_VOICE
}

data class AdultScreenDecision(
    val blocked: Boolean,
    val category: String,
    val ruleCode: String,
    /** Transient in-memory matched token/host ONLY; never logged, persisted, or serialized. */
    val transientMatchedTerm: String? = null
)

/**
 * Pure Kotlin privacy-preserving evaluator for L2 (URL), L3 (Search Query / Autocomplete / Voice),
 * and L4 (Browser & YouTube Screen Text).
 *
 * Uses SHA-256 normalized token hashes from asset profiles so no raw explicit wordlists live in
 * Kotlin source, enforces word-boundary + Scunthorpe protection, and NEVER returns raw typed text
 * or URLs in [AdultScreenDecision]. Zero `android.*` imports.
 */
class EvaluateAdultContentUseCase(
    private val domainTrie: DomainSuffixTrie,
    private val blockedTokenHashes: Set<String>,
    private val collapsedPhraseHashes: Set<String>
) {
    fun evaluate(
        rawInput: String,
        surface: AdultScreenSurface,
        isDebugBuild: Boolean = false
    ): AdultScreenDecision {
        if (rawInput.isBlank() || rawInput.trim().length < 2) return ALLOWED

        val candidates = if (surface == AdultScreenSurface.BROWSER_URL || surface == AdultScreenSurface.SEARCH_BOX) {
            SearchNormalizer.extractUrlInspectionSegments(rawInput)
        } else {
            listOf(rawInput)
        }

        for (segment in candidates) {
            // 1. Structural domain / TLD / proxy-unwrapped host check (exact host or subdomain via Trie)
            val candidateHost = DomainSuffixTrie.normalizeHost(segment)
            if (candidateHost != null) {
                if (isDebugBuild && (candidateHost == DEBUG_TEST_DOMAIN || candidateHost.endsWith(".$DEBUG_TEST_DOMAIN"))) {
                    return AdultScreenDecision(true, "ADULT_DOMAIN", "DEBUG_TEST_DOMAIN", candidateHost)
                }
                when (domainTrie.classify(candidateHost)) {
                    DomainMatchCategory.ADULT_TLD -> return AdultScreenDecision(true, "ADULT_TLD", "RULE_TLD", candidateHost)
                    DomainMatchCategory.ADULT_DOMAIN -> return AdultScreenDecision(true, "ADULT_DOMAIN", "RULE_DOMAIN", candidateHost)
                    DomainMatchCategory.DEBUG_TEST_DOMAIN -> if (isDebugBuild) {
                        return AdultScreenDecision(true, "ADULT_DOMAIN", "DEBUG_TEST_DOMAIN", candidateHost)
                    }
                    DomainMatchCategory.NONE -> Unit
                }
            }

            // 2. Normalized search / title / visible text check
            val normalized = SearchNormalizer.normalizeSurfaceText(segment)
            if (normalized.length < 2) continue

            if (isDebugBuild) {
                extractMatchedDebugToken(normalized)?.let { tok ->
                    return AdultScreenDecision(true, "ADULT_SEARCH", "DEBUG_TEST_TOKEN", tok)
                }
            }

            val words = SearchNormalizer.tokenizeWords(normalized)
            if (words.isEmpty()) {
                // Single-char separated obfuscation check (e.g. "x x x" or "f g t e s t")
                val compact = collapseSingleCharTokens(normalized)
                if (compact != null && matchesHashedRule(compact, isDebugBuild, allowCollapsedPhrase = true)) {
                    return AdultScreenDecision(true, "ADULT_SEARCH", "RULE_OBFUSCATED_SPACED", compact)
                }
                continue
            }

            // Check individual word tokens & obfuscated single tokens with word-boundary immunity
            for (word in words) {
                if (word in BENIGN_ALLOWLIST) continue
                if (matchesHashedRule(word, isDebugBuild, allowCollapsedPhrase = false)) {
                    return AdultScreenDecision(true, categoryForSurface(surface), "RULE_TOKEN", word)
                }
                val leetWord = SearchNormalizer.decodeLeetspeakAndCollapse(word, maxRepeats = 2, stripSpaces = true)
                if (leetWord.length >= 3 && leetWord !in BENIGN_ALLOWLIST &&
                    matchesHashedRule(leetWord, isDebugBuild, allowCollapsedPhrase = false)
                ) {
                    return AdultScreenDecision(true, categoryForSurface(surface), "RULE_LEET_TOKEN", leetWord)
                }
                val singleRepeat = SearchNormalizer.decodeLeetspeakAndCollapse(word, maxRepeats = 1, stripSpaces = true)
                if (singleRepeat.length >= 3 && singleRepeat !in BENIGN_ALLOWLIST &&
                    matchesHashedRule(singleRepeat, isDebugBuild, allowCollapsedPhrase = false)
                ) {
                    return AdultScreenDecision(true, categoryForSurface(surface), "RULE_STRETCHED_TOKEN", singleRepeat)
                }
            }

            // Check bigrams (2-word explicit phrases)
            for (i in 0 until words.size - 1) {
                val bigram = "${words[i]} ${words[i + 1]}"
                if (matchesHashedRule(bigram, isDebugBuild, allowCollapsedPhrase = false)) {
                    return AdultScreenDecision(true, categoryForSurface(surface), "RULE_BIGRAM", bigram)
                }
            }

            // Check spaced single-character runs (e.g. "x x x" or spaced tokens)
            val spacedMerged = collapseSingleCharTokens(normalized)
            if (spacedMerged != null && matchesHashedRule(spacedMerged, isDebugBuild, allowCollapsedPhrase = true)) {
                return AdultScreenDecision(true, categoryForSurface(surface), "RULE_SPACED", spacedMerged)
            }

            // Check collapsed search-bar / URL-path obfuscations (only on search boxes & URLs)
            if (surface == AdultScreenSurface.BROWSER_URL || surface == AdultScreenSurface.SEARCH_BOX ||
                surface == AdultScreenSurface.AUTOCOMPLETE_OR_VOICE
            ) {
                val fullyCollapsed = SearchNormalizer.decodeLeetspeakAndCollapse(normalized, maxRepeats = 2, stripSpaces = true)
                if (fullyCollapsed.length >= 4 && matchesHashedRule(fullyCollapsed, isDebugBuild, allowCollapsedPhrase = true)) {
                    return AdultScreenDecision(true, categoryForSurface(surface), "RULE_COLLAPSED_QUERY", fullyCollapsed)
                }
            }
        }

        return ALLOWED
    }

    private fun matchesHashedRule(token: String, isDebugBuild: Boolean, allowCollapsedPhrase: Boolean): Boolean {
        if (isDebugBuild && matchesDebugTestTokens(token)) return true
        val digest = SearchNormalizer.sha256Prefix(token)
        if (digest in blockedTokenHashes) return true
        return allowCollapsedPhrase && digest in collapsedPhraseHashes
    }

    private fun matchesDebugTestTokens(normalized: String): Boolean =
        extractMatchedDebugToken(normalized) != null

    private fun extractMatchedDebugToken(normalized: String): String? {
        val alphaNumOnly = normalized.replace(NON_ALPHANUM_REGEX, "")
        val compact = SearchNormalizer.decodeLeetspeakAndCollapse(normalized, maxRepeats = 1, stripSpaces = true)
            .replace("_", "")
        return when {
            normalized.contains(DEBUG_TEST_TOKEN) ||
                alphaNumOnly.contains(DEBUG_TEST_TOKEN_COMPACT) ||
                compact.contains(DEBUG_TEST_TOKEN_COMPACT) ||
                compact.contains(DEBUG_TEST_TOKEN_LEET) ||
                compact.contains(DEBUG_TEST_TOKEN_LEET_L) -> DEBUG_TEST_TOKEN
            normalized.contains(DEBUG_TEST_HINGLISH_TOKEN) ||
                alphaNumOnly.contains(DEBUG_TEST_HINGLISH_COMPACT) ||
                compact.contains(DEBUG_TEST_HINGLISH_COMPACT) ||
                compact.contains(DEBUG_TEST_HINGLISH_LEET) -> DEBUG_TEST_HINGLISH_TOKEN
            else -> null
        }
    }

    private fun collapseSingleCharTokens(normalized: String): String? {
        val parts = normalized.trim().split(WHITESPACE_REGEX)
        val singleRun = StringBuilder()
        var singleCount = 0
        for (p in parts) {
            if (p.length == 1 && p[0].isLetterOrDigit()) {
                singleRun.append(p[0])
                singleCount++
            }
        }
        return if (singleCount >= 3) singleRun.toString().lowercase(Locale.ROOT) else null
    }

    private fun categoryForSurface(surface: AdultScreenSurface): String = when (surface) {
        AdultScreenSurface.BROWSER_URL, AdultScreenSurface.BROWSER_TITLE, AdultScreenSurface.BROWSER_PAGE_TEXT -> "ADULT_BROWSER"
        AdultScreenSurface.SEARCH_BOX, AdultScreenSurface.AUTOCOMPLETE_OR_VOICE -> "ADULT_SEARCH"
        AdultScreenSurface.YOUTUBE_METADATA -> "ADULT_VIDEO"
    }

    companion object {
        const val DEBUG_TEST_DOMAIN = "fg-test-blocked-domain.invalid"
        const val DEBUG_TEST_TOKEN = "fg_test_adult_query_9x7k"
        private const val DEBUG_TEST_TOKEN_COMPACT = "fgtestadultquery9x7k"
        private const val DEBUG_TEST_TOKEN_LEET = "fgtestadultquery9xtk"
        private const val DEBUG_TEST_TOKEN_LEET_L = "fgtestaduitquery9xtk"
        const val DEBUG_TEST_HINGLISH_TOKEN = "fg_pariksha_nishedh_9x7k"
        private const val DEBUG_TEST_HINGLISH_COMPACT = "fgparikshanishedh9x7k"
        private const val DEBUG_TEST_HINGLISH_LEET = "fgparikshanishedh9xtk"
        private val NON_ALPHANUM_REGEX = Regex("[^a-z0-9]")
        private val WHITESPACE_REGEX = Regex("\\s+")
        val ALLOWED = AdultScreenDecision(false, "NONE", "ALLOW")

        // Benign medical, educational, geographic, and daily words that must never trigger on collapsed scans.
        private val BENIGN_ALLOWLIST = setOf(
            "scunthorpe", "sussex", "essex", "middlesex", "wessex", "sexton", "sextant",
            "sexagesimal", "unisex", "bisector", "dissect", "intersect", "section",
            "therapist", "psychotherapist", "physiotherapist", "analyst", "analysis",
            "cocktail", "peacock", "shuttlecock", "hancock", "cockpit", "buttercup",
            "assignment", "class", "classic", "classical", "classification", "passion",
            "pass", "compass", "bypass", "glasses", "grass", "brass", "bass",
            "titration", "constitution", "institution", "prosthesis", "prostate",
            "breast", "breastfeeding", "gynecology", "urology", "obstetrics",
            "anatomy", "biology", "reproductive", "contraception", "puberty",
            "arsenal", "mishit", "scunthorpe", "pakistan", "afghanistan",
            "horoscope", "scrapbook", "skyscraper", "cumberland", "dickens"
        )
    }
}
