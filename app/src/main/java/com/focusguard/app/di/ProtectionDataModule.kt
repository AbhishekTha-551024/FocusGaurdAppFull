package com.focusguard.app.di

import com.focusguard.app.domain.repository.UninstallProtectionStateProvider
import com.focusguard.app.feature.settings.data.repository.ProtectionRepositoryImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Binds [UninstallProtectionStateProvider] to [ProtectionRepositoryImpl] (single source of truth).
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class ProtectionDataModule {

    @Binds
    @Singleton
    abstract fun bindUninstallProtectionStateProvider(
        impl: ProtectionRepositoryImpl
    ): UninstallProtectionStateProvider
}
