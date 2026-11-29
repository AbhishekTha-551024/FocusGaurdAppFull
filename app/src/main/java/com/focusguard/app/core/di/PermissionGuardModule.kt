package com.focusguard.app.core.di

import android.os.SystemClock
import com.focusguard.app.domain.policy.MonotonicClock
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class PermissionGuardModule {
    @Binds
    @Singleton
    abstract fun bindMonotonicClock(impl: AndroidMonotonicClock): MonotonicClock
}

class AndroidMonotonicClock @javax.inject.Inject constructor() : MonotonicClock {
    override fun elapsedRealtimeMs(): Long = SystemClock.elapsedRealtime()
}
