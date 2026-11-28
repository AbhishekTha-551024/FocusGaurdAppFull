package com.focusguard.app.domain.model

enum class DomainMatchCategory {
    NONE,
    ADULT_TLD,
    ADULT_DOMAIN,
    DEBUG_TEST_DOMAIN
}

/**
 * Pure Kotlin reversed-label suffix trie for O(hostname.length) URL/host matching.
 *
 * Matches exact hostnames and any subdomains (`sub.blocked.tld` matches `blocked.tld`)
 * without false substring collisions (`notblocked.tld` never matches `blocked.tld`).
 * Zero `android.*` dependencies.
 */
class DomainSuffixTrie(
    adultTlds: Set<String> = DEFAULT_ADULT_TLDS,
    blockedDomains: Set<String> = emptySet(),
    debugTestDomains: Set<String> = emptySet()
) {
    private class Node {
        var children: HashMap<String, Node>? = null
        var category: DomainMatchCategory? = null
    }

    private val root = Node()
    private val normalizedTlds: Set<String> = adultTlds
        .mapNotNull { t ->
            val clean = t.trim().lowercase().removePrefix(".")
            if (clean.isEmpty()) null else ".$clean"
        }
        .toHashSet()

    val domainCount: Int

    init {
        var count = 0
        blockedDomains.forEach { d ->
            if (insertHost(d, DomainMatchCategory.ADULT_DOMAIN)) count++
        }
        debugTestDomains.forEach { d ->
            if (insertHost(d, DomainMatchCategory.DEBUG_TEST_DOMAIN)) count++
        }
        domainCount = count
    }

    private fun insertHost(rawHost: String, category: DomainMatchCategory): Boolean {
        val clean = normalizeHost(rawHost) ?: return false
        val labels = clean.split('.')
        var curr = root
        for (i in labels.size - 1 downTo 0) {
            val label = labels[i]
            if (label.isEmpty()) continue
            val map = curr.children ?: HashMap<String, Node>(2).also { curr.children = it }
            curr = map.getOrPut(label) { Node() }
        }
        curr.category = category
        return true
    }

    fun classify(rawHost: String): DomainMatchCategory {
        val clean = normalizeHost(rawHost) ?: return DomainMatchCategory.NONE
        val labels = clean.split('.')
        var curr = root
        for (i in labels.size - 1 downTo 0) {
            val label = labels[i]
            if (label.isEmpty()) continue
            val next = curr.children?.get(label) ?: break
            if (next.category != null) {
                return next.category!!
            }
            curr = next
        }
        for (tld in normalizedTlds) {
            if (clean.endsWith(tld) && clean.length > tld.length) {
                return DomainMatchCategory.ADULT_TLD
            }
        }
        return DomainMatchCategory.NONE
    }

    fun isBlocked(rawHost: String): Boolean = classify(rawHost) != DomainMatchCategory.NONE

    companion object {
        val DEFAULT_ADULT_TLDS = setOf(
            ".xxx", ".porn", ".adult", ".sex", ".cam", ".erotic"
        )

        fun normalizeHost(raw: String): String? {
            var s = raw.trim().lowercase().trimEnd('.')
            if (s.isEmpty() || s.length > 253) return null
            if (s.startsWith("http://")) s = s.removePrefix("http://")
            if (s.startsWith("https://")) s = s.removePrefix("https://")
            val slashIdx = s.indexOf('/')
            if (slashIdx >= 0) s = s.substring(0, slashIdx)
            val atIdx = s.lastIndexOf('@')
            if (atIdx >= 0) s = s.substring(atIdx + 1)
            val colonIdx = s.indexOf(':')
            if (colonIdx >= 0) s = s.substring(0, colonIdx)
            if (s.isEmpty() || !s.contains('.')) return null
            if (s.all { it.isDigit() || it == '.' }) return null
            return s
        }
    }
}
