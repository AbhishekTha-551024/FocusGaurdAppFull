package com.focusguard.app.ui.challenge

import android.content.Context
import com.focusguard.app.domain.policy.TypingAttemptLedger
import com.focusguard.app.domain.policy.TypingChallengeClock
import com.focusguard.app.domain.policy.TypingChallengePolicy
import com.focusguard.app.usage.SystemTimeLimitClock
import dagger.Module
import dagger.Provides
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object TypingChallengeModule {
    @Provides
    fun policy(clock: SystemTimeLimitClock): TypingChallengePolicy =
        TypingChallengePolicy(object : TypingChallengeClock {
            override fun elapsedMillis(): Long = clock.elapsedRealtimeMillis()
            override fun dayKey(): String = clock.currentDayKey()
        })

    @Provides
    @Singleton
    fun attempts(@ApplicationContext context: Context): TypingAttemptLedger =
        PreferencesTypingAttemptLedger(context)
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface TypingChallengeDependencies {
    fun typingChallengePolicy(): TypingChallengePolicy
    fun typingAttemptLedger(): TypingAttemptLedger
}

private class PreferencesTypingAttemptLedger(context: Context) : TypingAttemptLedger {
    private val prefs = context.getSharedPreferences("focusguard_typing_attempts", Context.MODE_PRIVATE)

    @Synchronized
    override fun count(dayKey: String): Int =
        if (prefs.getString(DAY_KEY, null) == dayKey) prefs.getInt(COUNT_KEY, 0) else 0

    @Synchronized
    override fun recordStart(dayKey: String): Int {
        val next = count(dayKey) + 1
        prefs.edit().putString(DAY_KEY, dayKey).putInt(COUNT_KEY, next).apply()
        return next
    }

    private companion object {
        const val DAY_KEY = "day"
        const val COUNT_KEY = "starts"
    }
}
