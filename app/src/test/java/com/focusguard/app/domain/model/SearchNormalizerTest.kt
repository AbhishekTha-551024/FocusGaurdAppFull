package com.focusguard.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchNormalizerTest {

    @Test
    fun normalizesZeroWidthDiacriticsHomoglyphsAndFullWidth() {
        // Zero-width spaces + accents + Cyrillic homoglyphs ('а','е','о') + full-width ASCII
        val obfuscated = "F\u200Bg_\uFF54\u0435st_\u0430dult"
        val normalized = SearchNormalizer.normalizeSurfaceText(obfuscated)
        assertEquals("fg_test_adult", normalized)
    }

    @Test
    fun decodesLeetspeakAndCollapsesStretchedCharacters() {
        val raw = "ffgg__73$\$7_@du17"
        val collapsed = SearchNormalizer.decodeLeetspeakAndCollapse(raw, maxRepeats = 1, stripSpaces = true)
        assertEquals("fg_test_aduit", collapsed)
    }

    @Test
    fun transliteratesDevanagariToLatin() {
        val hindi = "परीक्षा"
        val normalized = SearchNormalizer.normalizeSurfaceText(hindi)
        assertTrue(normalized.contains("pariksh"))
    }

    @Test
    fun unwrapsAmpCacheTranslateAndRedirectWrappers() {
        val amp = "https://example.cdn.ampproject.org/c/s/fg-test-blocked-domain.invalid/v/1"
        assertTrue(SearchNormalizer.extractUrlInspectionSegments(amp).any { it.contains("fg-test-blocked-domain.invalid") })

        val cache = "cache:https://fg-test-blocked-domain.invalid/home"
        assertTrue(SearchNormalizer.extractUrlInspectionSegments(cache).any { it == "https://fg-test-blocked-domain.invalid/home" })

        val translate = "https://fg--test--blocked--domain-invalid.translate.goog/page"
        val translateSegs = SearchNormalizer.extractUrlInspectionSegments(translate)
        assertTrue(translateSegs.any { it.contains("fg-test-blocked-domain.invalid") })

        val redirect = "https://search.example/go?u=https%3A%2F%2Ffg-test-blocked-domain.invalid%2Fitem"
        assertTrue(SearchNormalizer.extractUrlInspectionSegments(redirect).any { it.contains("fg-test-blocked-domain.invalid") })

        val chromeInsecureSuffix = "127.0.0.1:8765/benign.html?u=https%3A%2F%2Ffg-test-blocked-domain.invalid. Connection is not secure"
        assertTrue(
            SearchNormalizer.extractUrlInspectionSegments(chromeInsecureSuffix).any {
                DomainSuffixTrie.normalizeHost(it) == "fg-test-blocked-domain.invalid"
            }
        )

        val chromeErrorPossessive = "fg-test-blocked-domain.invalid\u2019s server IP address could not be found."
        assertTrue(
            SearchNormalizer.extractUrlInspectionSegments(chromeErrorPossessive).any {
                DomainSuffixTrie.normalizeHost(it) == "fg-test-blocked-domain.invalid"
            }
        )
    }

    @Test
    fun sha256PrefixIsDeterministic16HexChars() {
        val h1 = SearchNormalizer.sha256Prefix("sampletoken")
        val h2 = SearchNormalizer.sha256Prefix("sampletoken")
        assertEquals(16, h1.length)
        assertEquals(h1, h2)
        assertTrue(h1.all { it in '0'..'9' || it in 'a'..'f' })
    }
}
