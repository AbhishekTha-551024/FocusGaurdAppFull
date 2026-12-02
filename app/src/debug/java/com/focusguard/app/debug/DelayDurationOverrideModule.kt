package com.focusguard.app.debug

import com.focusguard.app.core.model.DelayDurationOverride
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

private const val DEBUG_DELAY_OVERRIDE_MS = 2L * 60_000L

@Module
@InstallIn(SingletonComponent::class)
object DelayDurationOverrideModule {

    @Provides
    @Singleton
    fun provideDelayDurationOverride(): DelayDurationOverride = object : DelayDurationOverride {
        override fun overrideDelayMs(): Long = DEBUG_DELAY_OVERRIDE_MS
    }
}
