package com.focusguard.app.feature.session.domain.usecase

import com.focusguard.app.blockers.SessionBlockManager
import com.focusguard.app.core.common.result.AppResult
import com.focusguard.app.core.model.AppInfo
import com.focusguard.app.domain.policy.EssentialAppEntry
import com.focusguard.app.feature.session.domain.repository.SessionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StartSessionUseCaseTest {

    private class FakeSessionRepository(
        var active: Boolean = false
    ) : SessionRepository {
        var startedDuration: Int? = null
        var startedPackages: Set<String>? = null

        override val sessionStateFlow: Flow<SessionBlockManager.SessionUiState> = emptyFlow()
        override fun getInstalledApps(forceRefresh: Boolean): Flow<List<AppInfo>> = emptyFlow()
        override fun getEssentialApps(): List<EssentialAppEntry> = emptyList()
        override fun getSyncSuitcasePackages(): Set<String> = emptySet()
        override fun getSyncSessionTotalMinutes(): Int = 25
        override suspend fun saveSuitcasePackages(packages: Set<String>): AppResult<Unit> = AppResult.Success(Unit)
        override fun isSessionCurrentlyActive(): Boolean = active
        override fun isTamperOrSettingsPackage(packageName: String): Boolean = false
        override fun startSession(durationMinutes: Int, suitcasePackages: Set<String>): AppResult<Unit> {
            startedDuration = durationMinutes
            startedPackages = suitcasePackages
            return AppResult.Success(Unit)
        }
    }

    @Test
    fun `snapshots pruned allowed apps and duration when starting valid session`() {
        val repo = FakeSessionRepository()
        val useCase = StartSessionUseCase(repo)

        val res = useCase(
            durationMinutes = 45,
            suitcasePackages = setOf("com.whatsapp", "com.uninstalled.pkg", "com.android.settings"),
            installedUserPackages = setOf("com.whatsapp", "com.android.settings"),
            essentialPackages = setOf("com.blockall.blocker")
        )

        assertTrue(res is AppResult.Success)
        assertEquals(45, repo.startedDuration)
        assertEquals(setOf("com.whatsapp"), repo.startedPackages)
    }

    @Test
    fun `rejects starting session when already active or duration out of range`() {
        val activeRepo = FakeSessionRepository(active = true)
        val activeUseCase = StartSessionUseCase(activeRepo)
        assertTrue(activeUseCase(25, emptySet()) is AppResult.Failure)

        val idleRepo = FakeSessionRepository(active = false)
        val idleUseCase = StartSessionUseCase(idleRepo)
        assertTrue(idleUseCase(0, emptySet()) is AppResult.Failure)
        assertTrue(idleUseCase(721, emptySet()) is AppResult.Failure)
    }
}
