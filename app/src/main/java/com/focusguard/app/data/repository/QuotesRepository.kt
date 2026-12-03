package com.focusguard.app.data.repository

import com.focusguard.app.domain.model.DailyQuote
import com.focusguard.app.domain.model.QuoteCategory
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

/**
 * Offline curated repository for Daily Quotes & Affirmations.
 * Provides category filtering and thread-safe non-repeating random rotation.
 */
@Singleton
class QuotesRepository @Inject constructor() {

    private val lastQuoteId = AtomicReference<String?>(null)

    fun getQuotesForCategory(
        category: QuoteCategory,
        savedIds: Set<String>
    ): List<DailyQuote> = when (category) {
        QuoteCategory.ALL -> CURATED_QUOTES
        QuoteCategory.SAVED -> CURATED_QUOTES.filter { it.id in savedIds }
        else -> CURATED_QUOTES.filter { it.category == category }
    }

    /**
     * Picks a fresh quote from [category] avoiding [lastQuoteId] (and [excludeId] if provided)
     * whenever at least 2 quotes exist in the pool. Falls back to [QuoteCategory.ALL] if
     * [QuoteCategory.SAVED] is currently empty.
     */
    fun pickNextQuote(
        category: QuoteCategory,
        savedIds: Set<String>,
        excludeId: String? = lastQuoteId.get(),
        random: Random = Random.Default
    ): DailyQuote {
        val primaryPool = getQuotesForCategory(category, savedIds)
        val pool = primaryPool.ifEmpty { CURATED_QUOTES }
        val candidates = if (pool.size > 1 && excludeId != null) {
            pool.filter { it.id != excludeId }.ifEmpty { pool }
        } else {
            pool
        }
        val chosen = candidates[random.nextInt(candidates.size)]
        lastQuoteId.set(chosen.id)
        return chosen
    }

    companion object {
        private val CURATED_QUOTES: List<DailyQuote> = buildList {
            fun addBatch(cat: QuoteCategory, prefix: String, lines: List<String>) {
                lines.forEachIndexed { idx, text ->
                    add(DailyQuote(id = "${prefix}_${idx + 1}", text = text, category = cat))
                }
            }

            addBatch(
                QuoteCategory.POSITIVITY, "pos", listOf(
                    "Small steps today build a future you will be proud of.",
                    "Your attention is your most valuable currency. Spend it wisely.",
                    "Every fresh hour is a clean slate waiting for your focus.",
                    "Good things grow where your energy consistently goes.",
                    "Choose progress over perfection, right here and right now.",
                    "Today is full of quiet wins if you stay present for them.",
                    "You are one disciplined decision away from a better day.",
                    "Brighter mornings start with intentional moments.",
                    "Notice what is going right before chasing what is next.",
                    "Optimism paired with action turns ordinary days into breakthroughs.",
                    "Let go of the scroll and step back into your real life.",
                    "What you nurture today becomes your strength tomorrow.",
                    "Keep your standards high and your distractions low.",
                    "A calm, hopeful mind sees opportunities others miss.",
                    "Your best work happens when you protect your peace.",
                    "Make today count for something that still matters next month."
                )
            )

            addBatch(
                QuoteCategory.PRODUCTIVITY, "prod", listOf(
                    "Starve your distractions. Feed your focus.",
                    "Discipline is choosing what you want most over what you want now.",
                    "Do the one hard thing first; the rest of the day gets lighter.",
                    "Motion is not progress. Protect deep work.",
                    "Five minutes of real focus beats an hour of half-attention.",
                    "Close the loop on what you started before opening anything new.",
                    "Your calendar reflects your priorities; guard your hours.",
                    "Consistency outperforms intensity every single week.",
                    "Say no to cheap dopamine so you can say yes to real mastery.",
                    "Great results are built in quiet, uninterrupted blocks.",
                    "Stop checking for updates and become the person making them.",
                    "One clear task, zero tabs, full presence.",
                    "Future you is watching what you do with the next ten minutes.",
                    "Excellence is a habit of refusing easy interruptions.",
                    "Put the phone down and pick up your momentum.",
                    "Focus is a superpower in a noisy world."
                )
            )

            addBatch(
                QuoteCategory.INNER_PEACE, "peace", listOf(
                    "Breathe in stillness. You do not need to rush this moment.",
                    "Silence the noise outside so you can hear yourself think.",
                    "Peace begins the moment you stop feeding restless urges.",
                    "Not every notification deserves a piece of your calm.",
                    "Slow down; clarity arrives when the mind settles.",
                    "You are allowed to be unreachable for a while.",
                    "Protect your quiet hours as fiercely as your deadlines.",
                    "A settled mind handles storms with grace.",
                    "Step back from the screen and return to your breath.",
                    "Stillness is not wasted time; it is where strength is restored.",
                    "Release what you cannot control and tend to what you can.",
                    "Calm is a choice you can make in the next five seconds.",
                    "Let this pause be a reset, not a setback.",
                    "Serenity grows when comparison stops.",
                    "Your mind deserves rest, not endless stimulation.",
                    "Be fully where your feet are right now."
                )
            )

            addBatch(
                QuoteCategory.RELATIONSHIPS, "rel", listOf(
                    "Give the people you love your full, undivided presence.",
                    "Put the screen away; real connection happens face to face.",
                    "Listen to understand, not while waiting to check your phone.",
                    "A kind word today outlasts a hundred online likes.",
                    "Show up for the people who show up for you.",
                    "Presence is the rarest and finest gift you can offer.",
                    "Protect time for conversations that truly matter.",
                    "Strong bonds are built in small, attentive moments.",
                    "Call someone you care about instead of scrolling strangers.",
                    "Be the friend who is genuinely there when it counts.",
                    "Patience and warmth turn ordinary moments into memories.",
                    "Your family remembers your attention, not your screen time.",
                    "Speak with honesty, listen with grace.",
                    "Invest your best energy in real relationships.",
                    "Gratitude shared aloud deepens every bond.",
                    "Look up from the glass and see who is beside you."
                )
            )

            addBatch(
                QuoteCategory.HARD_TIMES, "hard", listOf(
                    "Tough seasons do not last, but resilient people do.",
                    "You have survived every hard day you thought would break you.",
                    "Stand firm; storms reveal roots you did not know you had.",
                    "Do not numb the struggle with distractions—walk through it.",
                    "Courage is taking the next small step even when tired.",
                    "Pressure shapes character when you refuse to quit.",
                    "Setbacks are chapters, never the whole story.",
                    "Hold the line on your habits, especially on heavy days.",
                    "Rest if you must, but never trade purpose for escape.",
                    "Every obstacle endured quietly builds unshakable grit.",
                    "You are stronger than the urge to check out.",
                    "Keep going; clarity often waits just past discomfort.",
                    "Hard days demand gentle patience and steady resolve.",
                    "Fall seven times, rise eight with wiser focus.",
                    "Storms clear the air for brighter mornings ahead.",
                    "Stay anchored to what matters when everything feels loud."
                )
            )

            addBatch(
                QuoteCategory.HEALTH_FITNESS, "health", listOf(
                    "Move your body today; your mind will thank you all week.",
                    "Drink water, stretch your spine, and step into daylight.",
                    "Sleep is the foundation of every sharp decision you make.",
                    "Treat your energy like a sacred resource.",
                    "A ten-minute walk beats an hour of mindless scrolling.",
                    "Stronger habits build a stronger, steadier body.",
                    "Nourish yourself well and protect your rest tonight.",
                    "Your posture and breath shape how you feel right now.",
                    "Train your body to match the ambition of your mind.",
                    "Consistency in small workouts beats occasional extremes.",
                    "Give your eyes a break from the glow and look at the horizon.",
                    "Healthy mornings create unstoppable afternoons.",
                    "Respect your body's need for real movement and real rest.",
                    "One good meal and one good sweat change the whole day.",
                    "Take care of your health now so it takes care of you later.",
                    "Energy is earned through sleep, movement, and focus."
                )
            )

            addBatch(
                QuoteCategory.RELIGION, "relig", listOf(
                    "Trust the process even when the path ahead is unclear.",
                    "Walk in faith, act with integrity, and leave the rest to grace.",
                    "A grateful heart turns what you have into more than enough.",
                    "Begin the day with prayer and purpose before noise enters.",
                    "Strength is renewed in quiet devotion and steady service.",
                    "Do good quietly and let your character speak.",
                    "Patience and humility open doors that hurry never can.",
                    "Guard your heart and mind for what is noble and true.",
                    "Seek wisdom before reacting; seek peace before speaking.",
                    "Every dawn is a mercy and a fresh chance to do right.",
                    "Anchor your soul in timeless truth, not passing trends.",
                    "Kindness, honesty, and self-control never go out of season.",
                    "Give thanks in the small things and stay faithful in the daily work.",
                    "Light shines brightest when you choose discipline over impulse.",
                    "Be slow to anger, quick to forgive, and steady in hope.",
                    "Live today with reverence, courage, and a generous spirit."
                )
            )
        }
    }
}
