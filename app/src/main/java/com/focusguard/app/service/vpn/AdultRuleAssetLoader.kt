package com.focusguard.app.service.vpn

import android.content.Context
import android.util.Log
import com.focusguard.app.domain.model.DomainSuffixTrie
import com.focusguard.app.domain.usecase.EvaluateAdultContentUseCase
import java.io.InputStream

private const val TAG = "AdultRuleAssetLoader"

data class AdultRuleProfile(
    val domainTrie: DomainSuffixTrie,
    val tokenHashes: Set<String>,
    val collapsedPhraseHashes: Set<String>
)

/**
 * Loads the versioned domain blocklist (StevenBlack/hosts MIT format) and SHA-256 hashed
 * search normalization profile from app assets into in-memory structures.
 */
object AdultRuleAssetLoader {

    fun load(context: Context?, isDebugBuild: Boolean): AdultRuleProfile {
        val blocklistStream = try {
            context?.assets?.open("adult_blocklist_v1.txt")
        } catch (e: Exception) {
            safeWarn("Failed opening adult_blocklist_v1.txt: ${e.message}")
            null
        }
        val profileJsonText = try {
            context?.assets?.open("adult_search_profile_v1.json")?.bufferedReader()?.use { it.readText() }
        } catch (e: Exception) {
            safeWarn("Failed opening adult_search_profile_v1.json: ${e.message}")
            null
        }
        return loadFromStreams(blocklistStream, profileJsonText, isDebugBuild)
    }

    fun loadFromStreams(
        blocklistStream: InputStream?,
        profileJsonText: String?,
        isDebugBuild: Boolean
    ): AdultRuleProfile {
        val domains = blocklistStream?.use { parseDomains(it.bufferedReader().lineSequence()) } ?: emptySet()
        val (tokenHashes, collapsedHashes) = parseSearchHashes(profileJsonText)
        val debugDomains = if (isDebugBuild) setOf(EvaluateAdultContentUseCase.DEBUG_TEST_DOMAIN) else emptySet()
        val trie = DomainSuffixTrie(
            blockedDomains = domains,
            debugTestDomains = debugDomains
        )
        safeInfo("Loaded adult rules: domains=${trie.domainCount} tokenHashes=${tokenHashes.size} debug=$isDebugBuild")
        return AdultRuleProfile(
            domainTrie = trie,
            tokenHashes = tokenHashes,
            collapsedPhraseHashes = collapsedHashes
        )
    }

    fun parseDomains(lines: Sequence<String>): Set<String> {
        val out = HashSet<String>(256)
        lines.forEach { raw ->
            val line = raw.trim()
            if (line.isNotEmpty() && !line.startsWith("#")) {
                // Support both plain domains and StevenBlack hosts lines ("0.0.0.0 domain")
                val token = if (line.startsWith("0.0.0.0 ") || line.startsWith("127.0.0.1 ")) {
                    line.substringAfter(' ').substringBefore('#').trim()
                } else {
                    line.substringBefore('#').trim()
                }
                if (token.isNotEmpty()) out.add(token.lowercase())
            }
        }
        return out
    }

    fun parseSearchHashes(rawJson: String?): Pair<Set<String>, Set<String>> {
        if (rawJson.isNullOrBlank()) return emptySet<String>() to emptySet()
        return try {
            val tokens = extractJsonStringArray(rawJson, "tokenHashes")
            val collapsed = extractJsonStringArray(rawJson, "collapsedPhraseHashes")
            tokens to collapsed
        } catch (e: Exception) {
            safeWarn("Failed parsing adult_search_profile_v1.json: ${e.message}")
            emptySet<String>() to emptySet()
        }
    }

    private fun extractJsonStringArray(rawJson: String, key: String): Set<String> {
        val keyRegex = Regex("\"$key\"\\s*:\\s*\\[(.*?)]", setOf(RegexOption.DOT_MATCHES_ALL))
        val body = keyRegex.find(rawJson)?.groupValues?.getOrNull(1) ?: return emptySet()
        val itemRegex = Regex("\"([^\"]+)\"")
        val out = HashSet<String>()
        itemRegex.findAll(body).forEach { m ->
            val v = m.groupValues[1].trim()
            if (v.isNotEmpty()) out.add(v)
        }
        return out
    }

    private fun safeInfo(msg: String) {
        runCatching { Log.i(TAG, msg) }
    }

    private fun safeWarn(msg: String) {
        runCatching { Log.w(TAG, msg) }
    }
}
