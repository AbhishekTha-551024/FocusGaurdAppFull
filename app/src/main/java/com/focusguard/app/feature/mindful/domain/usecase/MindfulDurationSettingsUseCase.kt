package com.focusguard.app.feature.mindful.domain.usecase

import com.focusguard.app.feature.mindful.domain.repository.MindfulAppsRepository
import javax.inject.Inject

class MindfulDurationSettingsUseCase @Inject constructor(
    private val repository: MindfulAppsRepository
) {
    val breathSeconds get() = repository.breathSeconds

    suspend fun saveBreathSeconds(seconds: Int) = repository.saveBreathSeconds(seconds)

    suspend fun readAllowanceMinutes(packageName: String) = repository.readAllowanceMinutes(packageName)

    suspend fun reduceAllowanceMinutes(packageName: String, minutes: Int) =
        repository.reduceAllowanceMinutes(packageName, minutes)
}
