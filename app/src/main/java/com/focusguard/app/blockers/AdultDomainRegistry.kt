package com.focusguard.app.blockers

import android.content.Context
import com.focusguard.app.BuildConfig
import com.focusguard.app.domain.model.DomainMatchCategory
import com.focusguard.app.domain.model.DomainSuffixTrie
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Authoritative O(hostname.length) domain & rule registry for on-device URL/search blocking.
 * Loaded from the versioned StevenBlack/hosts-format asset profile with optional
 * debug-only test domain injection (`BuildConfig.DEBUG` only).
 */
@Singleton
class AdultDomainRegistry internal constructor(
    val profile: AdultRuleProfile
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(
        AdultRuleAssetLoader.load(context, BuildConfig.DEBUG)
    )

    val trie: DomainSuffixTrie get() = profile.domainTrie

    fun classifyDomain(name: String): DomainMatchCategory = trie.classify(name)

    fun isAdultDomain(name: String): Boolean = trie.isBlocked(name)
}
