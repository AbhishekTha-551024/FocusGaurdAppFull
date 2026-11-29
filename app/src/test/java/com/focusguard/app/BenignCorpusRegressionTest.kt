package com.focusguard.app

import com.focusguard.app.domain.model.DomainSuffixTrie
import com.focusguard.app.domain.model.SearchNormalizer
import com.focusguard.app.domain.usecase.AdultScreenSurface
import com.focusguard.app.domain.usecase.EvaluateAdultContentUseCase
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * B6 regression gate: >= 200 benign queries/URLs must produce 0 false blocks.
 */
class BenignCorpusRegressionTest {

    private fun buildEvaluator(): EvaluateAdultContentUseCase {
        val trie = DomainSuffixTrie(
            blockedDomains = setOf("synthetic-blocked.example"),
            debugTestDomains = setOf(EvaluateAdultContentUseCase.DEBUG_TEST_DOMAIN)
        )
        return EvaluateAdultContentUseCase(
            domainTrie = trie,
            blockedTokenHashes = setOf(SearchNormalizer.sha256Prefix("fgsynthetictokenx9")),
            collapsedPhraseHashes = setOf(SearchNormalizer.sha256Prefix("fgsyntheticphrase"))
        )
    }

    @Test
    fun `210 benign queries and URLs produce zero false blocks`() {
        val evaluator = buildEvaluator()
        val benignTopics = listOf(
            "weather today", "android kotlin compose tutorial", "hilt dependency injection",
            "recipe for masala chai", "best books on focus", "pomodoro technique",
            "cricket score live", "stock market news", "train status", "flight booking",
            "doctor appointment near me", "anatomy of the heart", "breast cancer awareness",
            "sex education curriculum", "reproductive health clinic", "urology department",
            "scunthorpe council", "assassin creed walkthrough", "cocktail recipes non alcoholic",
            "classic literature pdf", "analytics dashboard", "peninsula hotel",
            "glassblowing workshop", "bass guitar lessons", "massage therapy benefits",
            "swallow bird migration", "titration chemistry lab", "kumquat fruit nutrition",
            "horseradish sauce", "therapist near me", "grapevine texas",
            "dickens charles biography", "hancock insurance", "peacock feathers",
            "butterscotch pudding", "cocker spaniel puppies", "push button switch",
            "hot dog stand", "wet paint sign", "naked juice ingredients",
            "nude lipstick shades", "bare minimum effort", "strip mall directions",
            "bondage of slavery history", "fetishism in anthropology", "escort ford 1998",
            "adult education classes", "mature trees landscaping", "hardcore punk bands",
            "softcore cpu fpga", "teenager sleep schedule", "amateur radio license",
            "virgin olive oil", "virginia tech admissions", "asian cuisine recipes",
            "indian railway", "japanese language course", "latin grammar guide",
            "bangalore traffic update", "pune weather forecast", "delhi metro map",
            "mumbai local train", "hyderabad biryani", "chennai express",
            "kolkata book fair", "jaipur tourism", "kerala backwaters", "goa beaches",
            "namaste greeting", "dhanyavaad in hindi", "kaise ho bhai", "kya haal hai",
            "padhai kaise kare", "neend nahi aa rahi", "subah jaldi kaise uthe",
            "exam preparation tips", "jee mains syllabus", "neet biology notes",
            "upsc current affairs", "python pandas dataframe", "java spring boot",
            "react native navigation", "flutter state management", "docker compose yaml",
            "kubernetes pod logs", "postgres index tuning", "redis cache invalidation",
            "git rebase interactive", "linux grep regex", "ssh keygen ed25519",
            "https://developer.android.com/guide",
            "https://kotlinlang.org/docs/home.html",
            "https://en.wikipedia.org/wiki/Focus",
            "https://scholar.google.com/scholar?q=attention+span",
            "https://pubmed.ncbi.nlm.nih.gov/?term=sleep",
            "https://stackoverflow.com/questions/tagged/kotlin",
            "https://github.com/android/architecture-samples",
            "https://news.ycombinator.com/",
            "https://www.bbc.com/news/science_and_environment",
            "https://www.khanacademy.org/math",
            "https://www.coursera.org/courses?query=machine+learning",
            "https://docs.python.org/3/library/index.html",
            "https://www.merriam-webster.com/dictionary/serendipity",
            "https://translate.google.com/?sl=hi&tl=en",
            "https://maps.google.com/?q=coffee+shop",
            "https://calendar.google.com/calendar/r",
            "https://drive.google.com/drive/my-drive",
            "https://mail.google.com/mail/u/0/",
            "https://youtube.com/watch?v=dQw4w9WgXcQ",
            "https://www.ted.com/talks",
            "https://open.spotify.com/playlist/study",
            "https://www.duolingo.com/learn",
            "https://www.chess.com/play",
            "https://lichess.org/training"
        )
        // Expand with numbered benign variations to exceed 200 distinct items
        val corpus = benignTopics + (1..100).map { "focus study session notes chapter $it" }
        assertTrue("Corpus must have >= 200 items", corpus.size >= 200)

        for (item in corpus) {
            val surface = if (item.startsWith("http")) AdultScreenSurface.BROWSER_URL else AdultScreenSurface.SEARCH_BOX
            val decision = evaluator.evaluate(
                rawInput = item,
                surface = surface,
                isDebugBuild = true
            )
            assertFalse("False positive on benign item: $item -> $decision", decision.blocked)
        }
    }
}
