package com.focusguard.app.feature.session.domain.usecase

import com.focusguard.app.core.common.result.AppError
import com.focusguard.app.core.common.result.AppResult
import com.focusguard.app.domain.policy.AllowedAppsPolicy
import com.focusguard.app.domain.policy.SessionStartValidation
import com.focusguard.app.feature.session.domain.repository.SessionRepository
import javax.inject.Inject

/**
 * Validates Deep Focus duration and snapshots the sanitized, pruned allowed-apps whitelist
 * into the active session configuration.
 */
class StartSessionUseCase @Inject constructor(
    private val repository: SessionRepository
) {
    operator fun invoke(
        durationMinutes: Int,
        suitcasePackages: Set<String>,
        installedUserPackages: Set<String> = suitcasePackages,
        essentialPackages: Set<String> = emptySet()
    ): AppResult<Unit> {
        if (repository.isSessionCurrentlyActive()) {
            return AppResult.Failure(
                AppError.ValidationError(
                    errorCode = "VAL-052",
                    errorMessage = "A Deep Focus session is already active."
                )
            )
        }
        return when (
            val validation = AllowedAppsPolicy.validateSessionStart(
                durationMinutes = durationMinutes,
                selectedPackages = suitcasePackages,
                installedUserPackages = installedUserPackages,
                essentialPackages = essentialPackages
            )
        ) {
            is SessionStartValidation.InvalidDuration -> AppResult.Failure(
                AppError.ValidationError(
                    errorCode = "VAL-051",
                    errorMessage = "Invalid focus duration: ${validation.durationMinutes} minutes."
                )
            )
            is SessionStartValidation.Valid -> repository.startSession(
                durationMinutes = validation.durationMinutes,
                suitcasePackages = validation.allowedPackages
            )
        }
    }
}
