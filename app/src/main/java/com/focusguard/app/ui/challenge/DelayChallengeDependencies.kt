package com.focusguard.app.ui.challenge

import com.focusguard.app.domain.repository.DelayChallengeGateway
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface DelayChallengeDependencies {
    fun delayChallengeGateway(): DelayChallengeGateway
}
