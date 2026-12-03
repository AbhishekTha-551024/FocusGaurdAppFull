package com.focusguard.app.core.engine

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.util.Log
import com.focusguard.app.BuildConfig
import com.focusguard.app.blockers.SessionBlockManager
import com.focusguard.app.core.database.dao.MindfulDao
import com.focusguard.app.core.datastore.DirectBootStorage
import com.focusguard.app.core.datastore.FocusGuardPreferences
import com.focusguard.app.core.model.RulesSnapshot
import com.focusguard.app.core.startup.CeStorageGate
import com.focusguard.app.core.startup.ProtectionStartupReadiness
import com.focusguard.app.data.repository.FocusGuardRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "RulesSnapshotSync"

/**
 * Reactively synchronizes Room database tables, Jetpack DataStore preferences,
 * and session state into the unified, thread-safe [RulesSnapshotHolder].
 */
@Singleton
class RulesSnapshotSynchronizer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val snapshotHolder: RulesSnapshotHolder,
    private val repository: FocusGuardRepository,
    private val mindfulDao: MindfulDao,
    private val preferences: FocusGuardPreferences,
    private val sessionBlockManager: SessionBlockManager,
    private val ceStorageGate: CeStorageGate,
    private val startupReadiness: ProtectionStartupReadiness
) {
    private var syncJob: Job? = null

    /**
     * Synchronously pre-loads DE/fast-read protection state into [RulesSnapshotHolder] and marks
     * [ProtectionStartupReadiness] ready before CE collectors or accessibility events run.
     */
    fun preloadFromDeCache(markReady: Boolean = true) {
        loadDirectBootCache()
        if (markReady) {
            val wasReady = startupReadiness.isReady()
            startupReadiness.markRulesSnapshotReady()
            if (BuildConfig.DEBUG && !wasReady && startupReadiness.isReady()) {
                Log.i("FG:Boot", "first guard-ready t=${SystemClock.elapsedRealtime()}")
            }
        }
    }

    fun start(scope: CoroutineScope) {
        preloadFromDeCache(markReady = true)

        syncJob?.cancel()
        syncJob = scope.launch {
            ceStorageGate.awaitUnlocked()
            val settingsWithOnboarding = combine(
                preferences.settingsSnapshot,
                preferences.isOnboardingComplete
            ) { settings, onboardingComplete ->
                settings to onboardingComplete
            }
            combine(
                repository.blockedApps,
                repository.blockedKeywordsSet,
                mindfulDao.getAllMindfulApps(),
                settingsWithOnboarding,
                sessionBlockManager.sessionStateFlow
            ) { blockedApps, keywords, mindfulApps, (settings, onboardingComplete), sessionState ->
                buildSnapshot(blockedApps, keywords, mindfulApps, settings, onboardingComplete, sessionState)
            }.collect { snapshot ->
                applySnapshot(snapshot)
            }
        }
    }

    /**
     * Immediately refreshes [RulesSnapshotHolder] and mirrors restored rules into `focusguard_de_cache`
     * once CE storage is unlocked (e.g., right after cloud restore on reinstall).
     */
    suspend fun refreshNow() {
        ceStorageGate.awaitUnlocked()
        val blockedApps = repository.blockedApps.first()
        val keywords = repository.blockedKeywordsSet.first()
        val mindfulApps = mindfulDao.getAllMindfulApps().first()
        val settings = preferences.settingsSnapshot.first()
        val onboardingComplete = preferences.isOnboardingComplete.first()
        val sessionState = sessionBlockManager.sessionStateFlow.value

        val snapshot = buildSnapshot(blockedApps, keywords, mindfulApps, settings, onboardingComplete, sessionState)
        applySnapshot(snapshot)
        mirrorRulesToDeCache(blockedApps.map { it.packageName.lowercase() }.toSet(), settings, onboardingComplete)
    }

    private fun buildSnapshot(
        blockedApps: List<com.focusguard.app.core.database.entity.BlockedAppEntity>,
        keywords: Set<String>,
        mindfulApps: List<com.focusguard.app.core.database.entity.MindfulAppEntity>,
        settings: FocusGuardPreferences.SettingsSnapshot,
        onboardingComplete: Boolean,
        sessionState: com.focusguard.app.blockers.SessionBlockManager.SessionUiState
    ): RulesSnapshot {
        val blockedPkgSet = HashSet<String>(blockedApps.size * 2)
        for (app in blockedApps) {
            blockedPkgSet.add(app.packageName.lowercase())
            blockedPkgSet.add(app.packageName)
        }

        val mindfulPkgSet = HashSet<String>(mindfulApps.size * 2)
        for (app in mindfulApps) {
            mindfulPkgSet.add(app.packageName.lowercase())
            mindfulPkgSet.add(app.packageName)
        }

        return RulesSnapshot(
            blockedPackages = blockedPkgSet,
            blockedKeywords = keywords,
            mindfulPackages = mindfulPkgSet,
            isUninstallProtectionEnabled = settings.isUninstallProtectionEnabled,
            isOnboardingComplete = onboardingComplete,
            isShortsBlockingEnabled = settings.isShortsReelsBlockEnabled || settings.isYouTubeShortsBlockEnabled,
            isReelsBlockingEnabled = settings.isShortsReelsBlockEnabled || settings.isInstagramReelsBlockEnabled || settings.isFacebookReelsBlockEnabled,
            isIncognitoBlockingEnabled = settings.isIncognitoBlockEnabled,
            isDeepFocusActive = sessionState.isActive,
            deepFocusSuitcasePackages = sessionState.packedPackages,
            isChallengeActive = settings.isChallengeActive,
            autoBlockNewApps = settings.isAutoBlockNewAppsEnabled,
            timestampMs = System.currentTimeMillis()
        )
    }

    private fun applySnapshot(snapshot: RulesSnapshot) {
        snapshotHolder.set(snapshot)
        val wasReady = startupReadiness.isReady()
        startupReadiness.markRulesSnapshotReady()
        if (BuildConfig.DEBUG && !wasReady && startupReadiness.isReady()) {
            Log.i("FG:Boot", "first guard-ready t=${SystemClock.elapsedRealtime()}")
        }
        Log.d(
            TAG,
            "RulesSnapshot atomically refreshed: ${snapshot.blockedPackages.size} blocked apps, " +
                "${snapshot.mindfulPackages.size} mindful apps, protection=${snapshot.isUninstallProtectionEnabled}"
        )
    }

    private fun mirrorRulesToDeCache(
        blockedPackages: Set<String>,
        settings: FocusGuardPreferences.SettingsSnapshot,
        onboardingComplete: Boolean
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return
        runCatching {
            DirectBootStorage.deCache(context).edit()
                .putStringSet("blocked_packages", blockedPackages)
                .putBoolean("onboarding_complete", onboardingComplete)
                .putBoolean("daily_quotes_enabled", settings.dailyQuotesEnabled)
                .putString("daily_quotes_category", settings.dailyQuotesCategory.id)
                .apply()
        }.onFailure { e ->
            Log.w(TAG, "Failed mirroring restored rules to DE cache: ${e.message}")
        }
    }

    private fun loadDirectBootCache() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                val dePrefs = DirectBootStorage.deCache(context)
                val readPrefs = DirectBootStorage.readCache(context)
                val deBlocked = dePrefs.getStringSet("blocked_packages", emptySet()) ?: emptySet()
                val isDeProtected = dePrefs.getBoolean("uninstall_protection_enabled", false)
                val isOnboardingDone =
                    readPrefs.getBoolean("onboarding_complete", false) ||
                        dePrefs.getBoolean("onboarding_complete", false)
                val isDeepFocusActive = sessionBlockManager.isSessionCurrentlyActive()
                val suitcase = sessionBlockManager.suitcasePackages.toSet()

                val blockedSet = HashSet<String>(deBlocked.size * 2)
                for (pkg in deBlocked) {
                    blockedSet.add(pkg.lowercase())
                    blockedSet.add(pkg)
                }

                snapshotHolder.update { current ->
                    current.copy(
                        blockedPackages = blockedSet,
                        isUninstallProtectionEnabled = isDeProtected,
                        isOnboardingComplete = isOnboardingDone,
                        isDeepFocusActive = isDeepFocusActive,
                        deepFocusSuitcasePackages = suitcase
                    )
                }
                Log.i(TAG, "Direct Boot DE cache loaded into snapshot: ${blockedSet.size} packages")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load Direct Boot cache into snapshot: ${e.message}")
            }
        }
    }
}
