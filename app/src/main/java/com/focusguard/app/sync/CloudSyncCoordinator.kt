package com.focusguard.app.sync

import android.util.Log
import com.focusguard.app.blockers.SessionBlockManager
import com.focusguard.app.core.engine.RulesSnapshotSynchronizer
import com.focusguard.app.core.model.AuthUser
import com.focusguard.app.core.startup.CeStorageGate
import com.focusguard.app.feature.auth.domain.repository.AuthRepository
import dagger.Lazy
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "CloudSyncCoordinator"

data class RestoreSummary(
    val restoredAppsCount: Int,
    val restoredKeywordsCount: Int
)

@Singleton
class CloudSyncCoordinator @Inject constructor(
    private val authRepository: AuthRepository,
    private val appBlockSync: AppBlockSync,
    private val keywordSync: KeywordSync,
    private val mindfulSync: MindfulSync,
    private val scheduleSync: ScheduleSync,
    private val timeLimitSync: TimeLimitSync,
    private val accountabilitySync: AccountabilitySync,
    private val preferencesAndStatsSync: PreferencesAndStatsSync,
    private val ceStorageGate: CeStorageGate,
    private val sessionBlockManager: Lazy<SessionBlockManager>,
    private val rulesSnapshotSynchronizer: Lazy<RulesSnapshotSynchronizer>
) {
    private val syncExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e(TAG, "Uncaught error in CloudSync scope: ${throwable.message}", throwable)
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + syncExceptionHandler)

    private val syncMutex = Mutex()
    private val isRestoringFromCloud = AtomicBoolean(false)
    private val _syncStatus = MutableStateFlow(SyncStatus.IDLE)
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()
    private val _restoreSummaryEvents = MutableSharedFlow<RestoreSummary>(extraBufferCapacity = 1)
    val restoreSummaryEvents: SharedFlow<RestoreSummary> = _restoreSummaryEvents.asSharedFlow()

    private var currentActiveUid: String? = null
    private val syncJobs = CopyOnWriteArrayList<Job>()

    fun startSync() {
        scope.launch {
            authRepository.currentUser.collect { user ->
                if (user != null && user.id != currentActiveUid) {
                    currentActiveUid = user.id
                    Log.i(TAG, "Authenticated user detected. Starting Cloud Sync...")
                    cancelActiveSyncJobs()
                    startSyncForUser(user)
                } else if (user == null) {
                    currentActiveUid = null
                    cancelActiveSyncJobs()
                    _syncStatus.value = SyncStatus.IDLE
                    Log.i(TAG, "No user logged in. Cloud Sync paused.")
                }
            }
        }
    }

    suspend fun syncNow(): Result<Unit> {
        val user = authRepository.syncCurrentUser ?: return Result.failure(IllegalStateException("No authenticated user"))
        return try {
            cancelActiveSyncJobs()
            startSyncForUser(user)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun cancelActiveSyncJobs() {
        syncJobs.forEach { it.cancel() }
        syncJobs.clear()
    }

    private suspend fun startSyncForUser(user: AuthUser) {
        syncMutex.withLock {
        _syncStatus.value = SyncStatus.SYNCING
        ceStorageGate.awaitUnlocked()

        val restoreSummary: RestoreSummary? = try {
            // Step 1: Initial Restore from Cloud (Firestore -> Room & Prefs)
            isRestoringFromCloud.set(true)
            val summary = restoreFromCloud(user.id)
            isRestoringFromCloud.set(false)
            if (summary != null) {
                Log.i(TAG, "Cloud restore phase completed successfully across all 7 sections.")
                rulesSnapshotSynchronizer.get().refreshNow()
                sessionBlockManager.get().updateStateFlow()
                if (summary.restoredAppsCount > 0 || summary.restoredKeywordsCount > 0) {
                    _restoreSummaryEvents.tryEmit(summary)
                }
            } else {
                Log.w(TAG, "Cloud restore encountered errors in one or more sections — aborting backup and observers to protect cloud data.")
            }
            summary
        } catch (e: Exception) {
            isRestoringFromCloud.set(false)
            Log.w(TAG, "Cloud restore threw unexpectedly — skipping backup to protect cloud data: ${e.message}")
            null
        }

        if (restoreSummary == null) {
            _syncStatus.value = SyncStatus.ERROR
            Log.w(TAG, "Aborting cloud sync: cloud restore did not fully succeed.")
            return@withLock
        }

        try {
            // Step 2: Push any local entries not yet in cloud
            backupLocalToCloud(user.id)
            _syncStatus.value = SyncStatus.SYNCED
            Log.i(TAG, "Initial bidirectional sync completed successfully.")
        } catch (e: Exception) {
            _syncStatus.value = SyncStatus.ERROR
            Log.w(TAG, "Cloud backup encountered an issue: ${e.message}")
        }

        // Step 3: Observe Local DB Changes and Mirror to Firestore
        val blocklistJob = appBlockSync.watchAndSync(scope, user.id, { isRestoringFromCloud.get() }) {
            _syncStatus.value = SyncStatus.SYNCED
        }
        val keywordsJob = keywordSync.watchAndSync(scope, user.id, { isRestoringFromCloud.get() }) {
            _syncStatus.value = SyncStatus.SYNCED
        }
        val mindfulJob = mindfulSync.watchAndSync(scope, user.id, { isRestoringFromCloud.get() }) {
            _syncStatus.value = SyncStatus.SYNCED
        }
        val schedulesJob = scheduleSync.watchAndSync(scope, user.id, { isRestoringFromCloud.get() }) {
            _syncStatus.value = SyncStatus.SYNCED
        }
        val timeLimitsJob = timeLimitSync.watchAndSync(scope, user.id, { isRestoringFromCloud.get() }) {
            _syncStatus.value = SyncStatus.SYNCED
        }
        val accountabilityJob = accountabilitySync.watchAndSync(scope, user.id, { isRestoringFromCloud.get() }) {
            _syncStatus.value = SyncStatus.SYNCED
        }
        val prefsAndStatsJob = preferencesAndStatsSync.watchAndSync(scope, user.id, { isRestoringFromCloud.get() }) {
            _syncStatus.value = SyncStatus.SYNCED
        }

        syncJobs.add(blocklistJob)
        syncJobs.add(keywordsJob)
        syncJobs.add(mindfulJob)
        syncJobs.add(schedulesJob)
        syncJobs.add(timeLimitsJob)
        syncJobs.add(accountabilityJob)
        syncJobs.add(prefsAndStatsJob)
        }
    }

    private suspend fun restoreFromCloud(uid: String): RestoreSummary? {
        Log.i(TAG, "Restoring cloud data...")
        val appsCount = appBlockSync.restoreWithCount(uid)
        val keywordsCount = keywordSync.restoreWithCount(uid)
        val r3 = mindfulSync.restore(uid)
        val r4 = scheduleSync.restore(uid)
        val r5 = timeLimitSync.restore(uid)
        val r6 = accountabilitySync.restore(uid)
        val r7 = preferencesAndStatsSync.restore(uid)
        if (appsCount == null || keywordsCount == null || !r3 || !r4 || !r5 || !r6 || !r7) {
            return null
        }
        return RestoreSummary(
            restoredAppsCount = appsCount,
            restoredKeywordsCount = keywordsCount
        )
    }

    private suspend fun backupLocalToCloud(uid: String) {
        appBlockSync.backup(uid)
        keywordSync.backup(uid)
        mindfulSync.backup(uid)
        scheduleSync.backup(uid)
        timeLimitSync.backup(uid)
        accountabilitySync.backup(uid)
        preferencesAndStatsSync.backup(uid)
    }
}

