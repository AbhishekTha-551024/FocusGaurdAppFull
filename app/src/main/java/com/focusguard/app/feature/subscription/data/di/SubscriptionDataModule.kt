package com.focusguard.app.feature.subscription.data.di

import com.focusguard.app.core.datastore.SubscriptionPreferences
import com.focusguard.app.core.datastore.SubscriptionStore
import com.focusguard.app.feature.subscription.data.BillingSdkClient
import com.focusguard.app.feature.subscription.data.RevenueCatSdkClient
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SubscriptionDataModule {

    @Binds
    @Singleton
    abstract fun bindSubscriptionStore(impl: SubscriptionPreferences): SubscriptionStore

    @Binds
    @Singleton
    abstract fun bindBillingSdkClient(impl: RevenueCatSdkClient): BillingSdkClient
}
