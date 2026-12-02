package com.focusguard.app.ui.challenge

import com.focusguard.app.core.datastore.UptimeLedger
import com.focusguard.app.feature.settings.data.repository.ChallengeRepositoryImpl
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface DelayChallengeDependencies {
    fun challengeRepository(): ChallengeRepositoryImpl
    fun uptimeLedger(): UptimeLedger
}
