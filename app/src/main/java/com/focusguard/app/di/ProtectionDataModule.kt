package com.focusguard.app.di

import com.focusguard.app.domain.repository.DelayChallengeGateway
import com.focusguard.app.domain.repository.UninstallProtectionStateProvider
import com.focusguard.app.feature.settings.data.repository.ChallengeRepositoryImpl
import com.focusguard.app.feature.settings.data.repository.ProtectionRepositoryImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Binds domain protection & delay challenge ports to their repository implementations.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class ProtectionDataModule {

    @Binds
    @Singleton
    abstract fun bindUninstallProtectionStateProvider(
        impl: ProtectionRepositoryImpl
    ): UninstallProtectionStateProvider

    @Binds
    @Singleton
    abstract fun bindDelayChallengeGateway(
        impl: ChallengeRepositoryImpl
    ): DelayChallengeGateway
}
