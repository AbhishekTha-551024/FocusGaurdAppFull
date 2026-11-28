package com.focusguard.app.domain.model

import java.net.URLDecoder
import java.security.MessageDigest
import java.text.Normalizer
import java.util.Locale

/**
 * Pure Kotlin text, obfuscation, homoglyph, Devanagari/Hinglish, and URL-wrapper normalizer.
 * Evaluates in memory only; never logs or persists inputs. Zero `android.*` imports.
 */
object SearchNormalizer {

    private val DIACRITICS = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val ZERO_WIDTH = Regex("[\\u200B-\\u200D\\u2060\\uFEFF]")
    private val SEPARATORS = Regex("[\\s._*,/\\\\|#~`'\":;!?()\\[\\]{}<>^&%+=\\-]+")
    private val REDIRECT_PARAM_KEYS = listOf("q", "query", "p", "wd", "text", "search_query", "url", "u", "target", "r", "imgurl")

    private val HOMOGLYPH_MAP = mapOf(
        // Cyrillic lookalikes -> Latin
        '\u0430' to 'a', '\u0435' to 'e', '\u043E' to 'o', '\u0440' to 'p',
        '\u0441' to 'c', '\u0443' to 'y', '\u0445' to 'x', '\u0456' to 'i',
        '\u0458' to 'j', '\u043A' to 'k', '\u043C' to 'm', '\u0442' to 't',
        '\u0432' to 'b', '\u043D' to 'h',
        // Greek lookalikes -> Latin
        '\u03B1' to 'a', '\u03B5' to 'e', '\u03BF' to 'o', '\u03C1' to 'p',
        '\u03BA' to 'k', '\u03BD' to 'v', '\u03C7' to 'x'
    )

    private val DEVANAGARI_TO_LATIN = mapOf(
        '\u0905' to "a", '\u0906' to "aa", '\u0907' to "i", '\u0908' to "ee",
        '\u0909' to "u", '\u090A' to "oo", '\u090F' to "e", '\u0910' to "ai",
        '\u0913' to "o", '\u0914' to "au",
        '\u0915' to "k", '\u0916' to "kh", '\u0917' to "g", '\u0918' to "gh",
        '\u091A' to "ch", '\u091B' to "chh", '\u091C' to "j", '\u091D' to "jh",
        '\u091F' to "t", '\u0920' to "th", '\u0921' to "d", '\u0922' to "dh",
        '\u0924' to "t", '\u0925' to "th", '\u0926' to "d", '\u0927' to "dh",
        '\u0928' to "n", '\u092A' to "p", '\u092B' to "ph", '\u092C' to "b",
        '\u092D' to "bh", '\u092E' to "m", '\u092F' to "y", '\u0930' to "r",
        '\u0932' to "l", '\u0935' to "v", '\u0936' to "sh", '\u0937' to "sh",
        '\u0938' to "s", '\u0939' to "h",
        '\u093E' to "a", '\u093F' to "i", '\u0940' to "i", '\u0941' to "u",
        '\u0942' to "u", '\u0947' to "e", '\u0948' to "ai", '\u094B' to "o",
        '\u094C' to "au", '\u0902' to "n", '\u0901' to "n", '\u094D' to ""
    )

    fun normalizeSurfaceText(raw: String): String {
        if (raw.isBlank()) return ""
        val noZw = ZERO_WIDTH.replace(raw, "")
        val decoded = decodePercentSafe(noZw)
        val nfkd = runCatching { Normalizer.normalize(decoded, Normalizer.Form.NFKD) }.getOrDefault(decoded)
        val strippedDiacritics = DIACRITICS.replace(nfkd, "")
        val sb = StringBuilder(strippedDiacritics.length)
        for (i in strippedDiacritics.indices) {
            val lower = strippedDiacritics[i].lowercaseChar()
            if (lower == '\u093C') continue // Drop Devanagari nukta modifier
            val devMapped = DEVANAGARI_TO_LATIN[lower]
            if (devMapped != null) {
                sb.append(devMapped)
                if (lower in '\u0915'..'\u0939') {
                    var nextIdx = i + 1
                    while (nextIdx < strippedDiacritics.length && strippedDiacritics[nextIdx] == '\u093C') {
                        nextIdx++
                    }
                    val next = strippedDiacritics.getOrNull(nextIdx)
                    val suppressedBySign = next != null && next in '\u093E'..'\u094D'
                    val followedByDevanagari = next != null && (next in '\u0901'..'\u0939')
                    if (!suppressedBySign && followedByDevanagari) {
                        sb.append('a')
                    }
                }
            } else {
                val mapped = HOMOGLYPH_MAP[lower] ?: fullWidthToAscii(lower)
                sb.append(mapped)
            }
        }
        return sb.toString().lowercase(Locale.ROOT).trim()
    }

    fun decodeLeetspeakAndCollapse(text: String, maxRepeats: Int = 2, stripSpaces: Boolean = false): String {
        if (text.isEmpty()) return ""
        val sb = StringBuilder(text.length)
        var prev = 0.toChar()
        var repeats = 0
        for (raw in text) {
            val ch = mapLeetChar(raw)
            if (stripSpaces && !ch.isLetterOrDigit() && ch != '_') continue
            if (!stripSpaces && ch in ".\\-*#~`'\":;!?()[]{}<>^&%=") continue
            if (ch == prev) {
                repeats++
                if (repeats >= maxRepeats) continue
            } else {
                repeats = 0
                prev = ch
            }
            sb.append(ch)
        }
        return sb.toString().trim()
    }

    /**
     * Extracts readable target candidates from normal URLs, AMP links, Google Cache (`cache:host`),
     * Google Translate (`translate.goog` / `u=`), and open-redirect query parameters (`?q=`, `?url=`).
     */
    fun extractUrlInspectionSegments(raw: String): List<String> {
        val segments = ArrayList<String>(6)
        val trimmed = decodePercentSafe(raw.trim())
        segments.add(trimmed)

        val candidates = ArrayList<String>(6)
        candidates.add(trimmed)
        if (trimmed.any { it.isWhitespace() }) {
            for (tok in trimmed.split(Regex("\\s+"))) {
                val cleaned = cleanHostToken(tok)
                if (cleaned.length >= 4 && (cleaned.contains('.') || cleaned.contains(':'))) {
                    candidates.add(cleaned)
                    segments.add(cleaned)
                }
            }
        }

        for (candidate in candidates) {
            val lower = candidate.lowercase(Locale.ROOT)
            // Google translate *.translate.goog encodes original dots as '-'
            val hostPart = DomainSuffixTrie.normalizeHost(candidate)
            if (hostPart != null && hostPart.endsWith(".translate.goog")) {
                val sub = hostPart.removeSuffix(".translate.goog").replace("--", "\u0000").replace('-', '.').replace('\u0000', '-')
                if (sub.contains('.')) segments.add(sub)
            }
            // AMP proxy: cdn.ampproject.org/c/s/<domain>/... or /amp/s/<domain>/...
            val ampMarker = when {
                lower.contains(".cdn.ampproject.org/c/s/") -> ".cdn.ampproject.org/c/s/"
                lower.contains(".cdn.ampproject.org/c/") -> ".cdn.ampproject.org/c/"
                lower.contains("/amp/s/") -> "/amp/s/"
                else -> null
            }
            if (ampMarker != null) {
                val idx = lower.indexOf(ampMarker) + ampMarker.length
                if (idx < candidate.length) segments.add(cleanHostToken(candidate.substring(idx)))
            }
            // Google Cache cache:<url>
            val cacheIdx = lower.indexOf("cache:")
            if (cacheIdx >= 0 && cacheIdx + 6 < candidate.length) {
                segments.add(cleanHostToken(candidate.substring(cacheIdx + 6)))
            }
            // Extract redirect / search query parameters
            val qMark = candidate.indexOf('?')
            if (qMark >= 0 && qMark + 1 < candidate.length) {
                val queryStr = candidate.substring(qMark + 1)
                for (pair in queryStr.split('&')) {
                    val eq = pair.indexOf('=')
                    if (eq <= 0) continue
                    val key = pair.substring(0, eq).lowercase(Locale.ROOT)
                    val valRaw = cleanHostToken(decodePercentSafe(pair.substring(eq + 1)))
                    if (key in REDIRECT_PARAM_KEYS && valRaw.isNotBlank()) {
                        segments.add(valRaw)
                    }
                }
            }
        }
        return segments.distinct()
    }

    private fun cleanHostToken(rawToken: String): String {
        var t = rawToken.trim().trimEnd('.', ',', ';', ':', '!', '?', ')', ']', '"', '\'', '\u2019')
        if (t.endsWith("'s", ignoreCase = true) || t.endsWith("\u2019s", ignoreCase = true)) {
            t = t.dropLast(2)
        }
        return t.trimEnd('.', ',', ';', ':')
    }

    fun tokenizeWords(normalized: String): List<String> {
        if (normalized.isBlank()) return emptyList()
        return SEPARATORS.split(normalized).filter { it.length >= 2 }
    }

    fun sha256Prefix(normalizedToken: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(normalizedToken.toByteArray(Charsets.UTF_8))
        return buildString(16) {
            for (i in 0 until 8) {
                val b = digest[i].toInt() and 0xFF
                append("0123456789abcdef"[b ushr 4])
                append("0123456789abcdef"[b and 0x0F])
            }
        }
    }

    private fun decodePercentSafe(s: String): String =
        if (!s.contains('%') && !s.contains('+')) s else runCatching { URLDecoder.decode(s, "UTF-8") }.getOrDefault(s)

    private fun mapLeetChar(c: Char): Char = when (c) {
        '0' -> 'o'
        '@', '4' -> 'a'
        '1', '!' -> 'i'
        '$', '5' -> 's'
        '3' -> 'e'
        '7', '+' -> 't'
        '(' -> 'c'
        '8' -> 'b'
        else -> c
    }

    private fun fullWidthToAscii(c: Char): Char =
        if (c in '\uFF01'..'\uFF5E') (c.code - 0xFEE0).toChar() else c
}
