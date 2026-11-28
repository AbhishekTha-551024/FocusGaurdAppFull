package com.focusguard.app.core.di

import com.focusguard.app.core.designsystem.feedback.AndroidHapticsEngine
import com.focusguard.app.core.designsystem.feedback.AndroidSoundEngine
import com.focusguard.app.core.designsystem.feedback.HapticsEngine
import com.focusguard.app.core.designsystem.feedback.SoundEngine
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class FeedbackModule {

    @Binds
    @Singleton
    abstract fun bindHapticsEngine(impl: AndroidHapticsEngine): HapticsEngine

    @Binds
    @Singleton
    abstract fun bindSoundEngine(impl: AndroidSoundEngine): SoundEngine
}
