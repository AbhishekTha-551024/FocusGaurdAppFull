package com.focusguard.app.debug

import com.focusguard.app.core.model.DelayDurationOverride
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DelayDurationOverrideModule {

    @Provides
    @Singleton
    fun provideDelayDurationOverride(): DelayDurationOverride = object : DelayDurationOverride {
        override fun overrideDelayMs(): Long? = null
    }
}
