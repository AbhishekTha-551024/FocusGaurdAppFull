package com.focusguard.app.blockers

import com.focusguard.app.domain.model.DomainMatchCategory
import com.focusguard.app.domain.usecase.EvaluateAdultContentUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class AdultDomainRegistryTest {

    private lateinit var registry: AdultDomainRegistry

    @Before
    fun setUp() {
        val candidates = listOf(
            File("app/src/main/assets"),
            File("src/main/assets")
        )
        val assetDir = candidates.firstOrNull { it.isDirectory }
            ?: error("Could not locate app/src/main/assets from ${File(".").absolutePath}")

        val blocklist = File(assetDir, "adult_blocklist_v1.txt")
        val profileJson = File(assetDir, "adult_search_profile_v1.json").readText()
        val profile = blocklist.inputStream().use { stream ->
            AdultRuleAssetLoader.loadFromStreams(
                blocklistStream = stream,
                profileJsonText = profileJson,
                isDebugBuild = true
            )
        }
        registry = AdultDomainRegistry(profile)
    }

    @Test
    fun shippedAssetsLoadNonEmptyBlocklistAndHashedSearchProfile() {
        assertTrue(registry.trie.domainCount >= 100)
        assertTrue(registry.profile.tokenHashes.size >= 20)
        assertTrue(registry.profile.collapsedPhraseHashes.size >= 10)
    }

    @Test
    fun debugTestDomainAndSubdomainsAreBlocked() {
        val domain = EvaluateAdultContentUseCase.DEBUG_TEST_DOMAIN
        assertTrue(registry.isAdultDomain(domain))
        assertTrue(registry.isAdultDomain("www.$domain"))
        assertTrue(registry.isAdultDomain("cdn.media.$domain."))
        assertEquals(DomainMatchCategory.DEBUG_TEST_DOMAIN, registry.classifyDomain(domain))
    }

    @Test
    fun adultTldIsBlocked() {
        assertTrue(registry.isAdultDomain("anything.xxx"))
        assertTrue(registry.isAdultDomain("sub.anything.porn"))
        assertEquals(DomainMatchCategory.ADULT_TLD, registry.classifyDomain("sample.adult"))
    }

    @Test
    fun lookalikeAndSafeDomainsAreNotBlocked() {
        assertFalse(registry.isAdultDomain("not-${EvaluateAdultContentUseCase.DEBUG_TEST_DOMAIN}"))
        assertFalse(registry.isAdultDomain("${EvaluateAdultContentUseCase.DEBUG_TEST_DOMAIN}.safe.example"))
        assertFalse(registry.isAdultDomain("google.com"))
        assertFalse(registry.isAdultDomain("dns.google"))
        assertFalse(registry.isAdultDomain("wikipedia.org"))
        assertFalse(registry.isAdultDomain("nih.gov"))
    }
}
