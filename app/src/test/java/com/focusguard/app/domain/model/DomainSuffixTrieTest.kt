package com.focusguard.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainSuffixTrieTest {

    private val trie = DomainSuffixTrie(
        blockedDomains = setOf("blocked-sample.example", "two.blocked-sub.example"),
        debugTestDomains = setOf("fg-test-blocked-domain.invalid")
    )

    @Test
    fun matchesExactAndDeepSubdomainsWithoutSubstringFalsePositives() {
        assertEquals(DomainMatchCategory.ADULT_DOMAIN, trie.classify("blocked-sample.example"))
        assertEquals(DomainMatchCategory.ADULT_DOMAIN, trie.classify("WWW.BLOCKED-SAMPLE.EXAMPLE."))
        assertEquals(DomainMatchCategory.ADULT_DOMAIN, trie.classify("a.b.c.blocked-sample.example"))
        assertTrue(trie.isBlocked("https://sub.blocked-sample.example/path?a=1"))

        // Parent domain not in list must stay allowed
        assertFalse(trie.isBlocked("blocked-sub.example"))
        assertTrue(trie.isBlocked("deep.two.blocked-sub.example"))

        // Substring collisions must NOT match
        assertFalse(trie.isBlocked("notblocked-sample.example"))
        assertFalse(trie.isBlocked("blocked-sample.example.other.org"))
    }

    @Test
    fun matchesDebugAndAdultTlds() {
        assertEquals(DomainMatchCategory.DEBUG_TEST_DOMAIN, trie.classify("m.fg-test-blocked-domain.invalid"))
        assertEquals(DomainMatchCategory.ADULT_TLD, trie.classify("host.xxx"))
        assertEquals(DomainMatchCategory.ADULT_TLD, trie.classify("site.porn"))
        assertEquals(DomainMatchCategory.NONE, trie.classify("dns.google"))
    }

    @Test
    fun normalizesUrlsAndIgnoresIpLiterals() {
        assertEquals("example.com", DomainSuffixTrie.normalizeHost("https://user@EXAMPLE.COM:8443/path"))
        assertNull(DomainSuffixTrie.normalizeHost("192.168.1.1"))
        assertNull(DomainSuffixTrie.normalizeHost("localhost"))
        assertNull(DomainSuffixTrie.normalizeHost(""))
    }
}
