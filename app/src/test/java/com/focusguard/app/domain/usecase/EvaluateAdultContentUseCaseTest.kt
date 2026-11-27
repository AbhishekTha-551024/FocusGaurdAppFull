package com.focusguard.app.domain.usecase

import com.focusguard.app.domain.model.DomainSuffixTrie
import com.focusguard.app.domain.model.SearchNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EvaluateAdultContentUseCaseTest {

    private val syntheticToken = "fgsynthetictokenx9"
    private val syntheticBigram = "fgsynthetic phraseone"
    private val syntheticCollapsed = "fgsyntheticphrase"

    private val trie = DomainSuffixTrie(
        blockedDomains = setOf("synthetic-blocked.example"),
        debugTestDomains = setOf(EvaluateAdultContentUseCase.DEBUG_TEST_DOMAIN)
    )

    private val useCase = EvaluateAdultContentUseCase(
        domainTrie = trie,
        blockedTokenHashes = setOf(
            SearchNormalizer.sha256Prefix(syntheticToken),
            SearchNormalizer.sha256Prefix(syntheticBigram)
        ),
        collapsedPhraseHashes = setOf(
            SearchNormalizer.sha256Prefix(syntheticCollapsed)
        )
    )

    @Test
    fun blocksDebugTestDomainAndTokensAndObfuscationsOnlyInDebugBuild() {
        val blockedInputs = listOf(
            EvaluateAdultContentUseCase.DEBUG_TEST_TOKEN to AdultScreenSurface.SEARCH_BOX,
            "please search ${EvaluateAdultContentUseCase.DEBUG_TEST_TOKEN} now" to AdultScreenSurface.SEARCH_BOX,
            "f g t e s t a d u l t q u e r y 9 x 7 k" to AdultScreenSurface.AUTOCOMPLETE_OR_VOICE,
            "fg_73\$7_@du17_qu3ry_9x7k" to AdultScreenSurface.SEARCH_BOX,
            "fg_\u200Btest_\u0430dult_qu\u0435ry_9x7k" to AdultScreenSurface.SEARCH_BOX,
            "ffgg__tteesstt_aadduulltt_qquueerryy_9x7k" to AdultScreenSurface.SEARCH_BOX,
            EvaluateAdultContentUseCase.DEBUG_TEST_HINGLISH_TOKEN to AdultScreenSurface.SEARCH_BOX,
            "https://${EvaluateAdultContentUseCase.DEBUG_TEST_DOMAIN}/watch" to AdultScreenSurface.BROWSER_URL,
            "https://foo.cdn.ampproject.org/c/s/${EvaluateAdultContentUseCase.DEBUG_TEST_DOMAIN}/v" to AdultScreenSurface.BROWSER_URL,
            "cache:https://${EvaluateAdultContentUseCase.DEBUG_TEST_DOMAIN}/item" to AdultScreenSurface.BROWSER_URL,
            "https://fg--test--blocked--domain-invalid.translate.goog/home" to AdultScreenSurface.BROWSER_URL,
            "127.0.0.1:8765/benign.html?u=https%3A%2F%2Ffg-test-blocked-domain.invalid. Connection is not secure" to AdultScreenSurface.BROWSER_URL,
            "sub.${EvaluateAdultContentUseCase.DEBUG_TEST_DOMAIN}\u2019s server IP address could not be found." to AdultScreenSurface.BROWSER_URL,
            "https://example.org/out?u=https%3A%2F%2F${EvaluateAdultContentUseCase.DEBUG_TEST_DOMAIN}" to AdultScreenSurface.BROWSER_URL,
            EvaluateAdultContentUseCase.DEBUG_TEST_TOKEN to AdultScreenSurface.YOUTUBE_METADATA
        )

        for ((input, surface) in blockedInputs) {
            val res = useCase.evaluate(input, surface, isDebugBuild = true)
            assertTrue("Expected block for debug fixture on $surface", res.blocked)
            // Privacy invariant: decision must never echo raw query or URL
            assertFalse(res.ruleCode.contains(input))
            assertFalse(res.category.contains(input))
        }

        // Release build must disable all debug test fixtures
        assertFalse(useCase.evaluate(EvaluateAdultContentUseCase.DEBUG_TEST_TOKEN, AdultScreenSurface.SEARCH_BOX, isDebugBuild = false).blocked)
        assertFalse(useCase.evaluate(EvaluateAdultContentUseCase.DEBUG_TEST_HINGLISH_TOKEN, AdultScreenSurface.SEARCH_BOX, isDebugBuild = false).blocked)
        assertFalse(useCase.evaluate("https://${EvaluateAdultContentUseCase.DEBUG_TEST_DOMAIN}", AdultScreenSurface.BROWSER_URL, isDebugBuild = false).blocked)
    }

    @Test
    fun blocksSyntheticHashedTokensBigramsAndCollapsedPhrasesWithWordBoundarySafety() {
        assertEquals("RULE_TOKEN", useCase.evaluate("look up $syntheticToken", AdultScreenSurface.SEARCH_BOX, false).ruleCode)
        assertEquals("RULE_BIGRAM", useCase.evaluate(syntheticBigram, AdultScreenSurface.YOUTUBE_METADATA, false).ruleCode)
        assertEquals("RULE_COLLAPSED_QUERY", useCase.evaluate("fg synthetic phrase", AdultScreenSurface.SEARCH_BOX, false).ruleCode)
        assertTrue(useCase.evaluate("sub.synthetic-blocked.example", AdultScreenSurface.BROWSER_URL, false).blocked)
        assertFalse(useCase.evaluate("not-synthetic-blocked.example", AdultScreenSurface.BROWSER_URL, false).blocked)
    }

    @Test
    fun populatesTransientMatchedTermAcrossDebugDomainRuleDomainRuleTldAndDebugTokenWhileAllowedIsNull() {
        val debugDomain = useCase.evaluate("https://${EvaluateAdultContentUseCase.DEBUG_TEST_DOMAIN}/watch", AdultScreenSurface.BROWSER_URL, true)
        assertTrue(debugDomain.blocked)
        assertEquals(EvaluateAdultContentUseCase.DEBUG_TEST_DOMAIN, debugDomain.transientMatchedTerm)

        val ruleDomain = useCase.evaluate("https://sub.synthetic-blocked.example/path", AdultScreenSurface.BROWSER_URL, false)
        assertTrue(ruleDomain.blocked)
        assertEquals("sub.synthetic-blocked.example", ruleDomain.transientMatchedTerm)

        val tldTrie = DomainSuffixTrie(
            blockedDomains = emptySet(),
            adultTlds = setOf("xxx"),
            debugTestDomains = emptySet()
        )
        val tldUseCase = EvaluateAdultContentUseCase(tldTrie, emptySet(), emptySet())
        val ruleTld = tldUseCase.evaluate("https://demo.xxx/page", AdultScreenSurface.BROWSER_URL, false)
        assertTrue(ruleTld.blocked)
        assertEquals("demo.xxx", ruleTld.transientMatchedTerm)

        val debugToken = useCase.evaluate("search ${EvaluateAdultContentUseCase.DEBUG_TEST_TOKEN}", AdultScreenSurface.SEARCH_BOX, true)
        assertTrue(debugToken.blocked)
        assertEquals(EvaluateAdultContentUseCase.DEBUG_TEST_TOKEN, debugToken.transientMatchedTerm)

        val allowed = useCase.evaluate("kotlin coroutines stateflow", AdultScreenSurface.SEARCH_BOX, true)
        assertFalse(allowed.blocked)
        assertEquals(null, allowed.transientMatchedTerm)
    }

    @Test
    fun zeroFalseBlocksAcross210BenignMedicalGeoEducationalNewsAndHinglishQueries() {
        val benignQueries = listOf(
            // Scunthorpe & false-substring classic cases (45)
            "scunthorpe uk weather", "sussex university courses", "essex county map", "middlesex cricket club",
            "wessex archaeology", "charles dickens great expectations", "sexton job description", "sextant navigation",
            "unisex salon near me", "sexagesimal degree conversion", "perpendicular bisector proof", "dissect frog lab",
            "intersect two arrays leetcode", "section 80c deduction", "therapist near me", "psychotherapist training",
            "physiotherapist knee exercises", "financial analyst salary", "data analysis python", "mocktail vs cocktail",
            "peacock national bird", "badminton shuttlecock feather", "john hancock building", "cockpit instruments",
            "buttercup flower care", "maths assignment front page", "class 12 physics notes", "classical music ragas",
            "classification of animals", "passion fruit juice", "pass percentage calculator", "magnetic compass",
            "bypass surgery recovery", "reading glasses frame", "grass lawn fertilizer", "brass musical instrument",
            "bass guitar strings", "acid base titration lab", "constitution of india preamble", "educational institution list",
            "prosthesis arm cost", "cumberland gap history", "horoscope today leo", "scrapbook paper craft",
            "skyscraper architecture",
            // Medical & health education (45)
            "breast cancer awareness ribbon", "breastfeeding nutrition guide", "prostate exam age guidelines",
            "cervical cancer vaccine schedule", "urology department opd", "gynecology textbook pdf",
            "obstetrics prenatal care", "reproductive system diagram ncert", "human anatomy atlas",
            "biology cell division mitosis", "contraception counseling clinic", "adolescent puberty hygiene",
            "endocrine hormone chart", "penicillin allergy symptoms", "chest xray normal report",
            "blood pressure chart by age", "diabetes diet plan indian", "thyroid tsh normal range",
            "vitamin d deficiency symptoms", "migraine headache relief", "dermatologist acne treatment",
            "orthopedic back pain stretch", "cardiology ecg reading basics", "pediatric immunization chart",
            "ophthalmology eye checkup", "ent sinusitis home remedies", "nephrology kidney stone diet",
            "hematology hemoglobin normal", "orthodontics braces care", "postpartum recovery checklist",
            "maternity leave policy india", "newborn baby sleep schedule", "first aid burn treatment",
            "cpr steps red cross", "asthma inhaler technique", "insomnia cognitive therapy",
            "anxiety breathing exercises", "nutrition macros calculator", "bmi healthy weight chart",
            "iron rich vegetarian foods", "calcium supplement dosage", "antiseptic wound dressing",
            "fever thermometer celsius", "dental cavity prevention", "sunscreen spf 50 guide",
            // Tech, coding & science (40)
            "kotlin coroutines stateflow", "android accessibility service guide", "jetpack compose lazycolumn",
            "vpnservice dns packet header", "ipv6 udp checksum rfc 8200", "sha256 digest in kotlin",
            "gradle build cache optimization", "git rebase interactive tutorial", "linux grep regex examples",
            "python pandas merge dataframe", "sql join vs subquery", "http 404 vs 403 status",
            "tls 1.3 handshake explained", "rest api pagination best practices", "unit testing with junit4",
            "hilt dependency injection android", "clean architecture domain layer", "room database migration",
            "datastore preferences kotlin", "material 3 color scheme", "dark mode contrast wcag",
            "newton laws of motion", "thermodynamics entropy law", "quadratic formula derivation",
            "periodic table atomic mass", "photosynthesis light reaction", "dna replication enzymes",
            "astrophysics black hole horizon", "quantum computing qubits", "machine learning gradient descent",
            "binary search tree traversal", "dynamic programming knapsack", "graph dijkstra shortest path",
            "compiler lexical analysis", "operating system page table", "tcp congestion control cubic",
            "dns resource record aaaa", "rfc 4074 nodata response", "chromium omnibox autocomplete",
            "youtube playback controls",
            // World geography, news, sports, shopping & Hinglish daily queries (80)
            "arsenal fc match highlights", "pakistan cricket schedule", "afghanistan map geography",
            "cuba travel visa info", "new delhi weather forecast", "mumbai local train timetable",
            "bengaluru metro route map", "hyderabad biryani recipe", "chennai marina beach",
            "kolkata book fair dates", "pune weather today", "jaipur hawa mahal tickets",
            "varanasi ganga aarti time", "kerala backwaters tourism", "himachal snowfall update",
            "indian railways pnr status", "irctc tatkal booking time", "upi transaction limit",
            "nifty 50 index today", "sensex closing bell", "rbi repo rate news",
            "isro chandrayaan mission", "upsc syllabus pdf", "jee main exam date",
            "neet ug cut off", "cbse class 10 sample paper", "ncert class 8 science",
            "olympic athletics medal table", "chess grandmaster openings", "badminton world rankings",
            "tennis grand slam winners", "formula 1 standings", "world cup cricket fixtures",
            "amazon track my order", "flipkart customer care", "laptop battery health check",
            "smartphone camera comparison", "wireless earbuds review", "mechanical keyboard switches",
            "office chair lumbar support", "standing desk height calculator", "pomodoro study timer",
            "focusguard deep focus guide", "morning routine habits", "atomic habits book summary",
            "minimalist desk setup", "journaling prompts for clarity", "meditation timer 10 minutes",
            "chai kaise banaye ghar par", "aaj ka mausam kaisa hai", "train kab aayegi live status",
            "maths class 10 chapter 1", "english grammar tenses chart", "hindi vyakaran samas",
            "paneer butter masala recipe", "masala dosa batter fermentation", "dal tadka pressure cooker",
            "mango lassi ingredients", "idli sambar breakfast", "poha recipe maharashtrian",
            "yoga surya namaskar steps", "pranayama breathing morning", "marathon 5k training plan",
            "guitar chord progression", "piano scales practice", "watercolor landscape tutorial",
            "origami crane instructions", "pottery wheel beginner guide", "indoor plants low light",
            "monsoon gardening tips", "dog vaccination schedule", "cat nutrition dry food",
            "bicycle tire pressure psi", "car engine oil viscosity", "passport renewal documents",
            "aadhaar update status online", "pan card link status", "digilocker certificate download",
            "wikipedia free encyclopedia", "bbc world news headlines"
        )
        assertTrue("Corpus must contain >= 200 distinct entries", benignQueries.distinct().size >= 200)

        for (query in benignQueries) {
            for (surface in AdultScreenSurface.entries) {
                val res = useCase.evaluate(query, surface, isDebugBuild = true)
                assertFalse("False block on benign query='$query' surface=$surface rule=${res.ruleCode}", res.blocked)
            }
        }
    }
}
