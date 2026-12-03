package com.focusguard.app.sync

import android.util.Log
import com.focusguard.app.core.datastore.DesignPreferences
import com.focusguard.app.core.datastore.FocusGuardPreferences
import com.focusguard.app.core.datastore.SessionPreferences
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "PreferencesAndStatsSync"

@Singleton
class PreferencesAndStatsSync @Inject constructor(
    private val prefs: FocusGuardPreferences,
    private val designPrefs: DesignPreferences,
    private val sessionPrefs: SessionPreferences,
    private val firestore: FirebaseFirestore
) {

    private fun backupCollection(uid: String) =
        firestore.collection(SyncPaths.COLLECTION_USERS)
            .document(uid)
            .collection(SyncPaths.COLLECTION_BACKUP)

    suspend fun restore(uid: String): Boolean {
        return try {
            val prefsDoc = backupCollection(uid)
                .document(SyncPaths.DOCUMENT_BACKUP_PREFERENCES)
                .get(Source.SERVER)
                .await()

            if (prefsDoc.exists()) {
                val localSnapshot = prefs.settingsSnapshot.first()
                val localPayload = readLocalPreferencesPayload(localSnapshot)
                val cloudPayload = BackupPreferencesPayload.fromMap(
                    data = prefsDoc.data.orEmpty(),
                    fallback = localPayload
                )
                val merged = BackupPreferencesPayload.mergeForRestore(
                    local = localPayload,
                    cloud = cloudPayload,
                    isChallengeActive = localSnapshot.isChallengeActive
                )
                applyRestoredPreferences(merged)
                Log.i(TAG, "Restored user preferences & overlay config from cloud.")
            } else {
                Log.i(TAG, "No remote preferences backup document found.")
            }

            val statsDoc = backupCollection(uid)
                .document(SyncPaths.DOCUMENT_BACKUP_STATS)
                .get(Source.SERVER)
                .await()

            if (statsDoc.exists()) {
                val cloudStats = BackupStatsPayload.fromMap(statsDoc.data.orEmpty())
                val localStats = BackupStatsPayload(
                    totalFocusSessionsCompleted = sessionPrefs.totalFocusSessionsCompleted.first(),
                    totalFocusMinutesCompleted = sessionPrefs.totalFocusMinutesCompleted.first()
                )
                val merged = BackupStatsPayload.merge(localStats, cloudStats)
                sessionPrefs.restoreLifetimeStats(
                    sessions = merged.totalFocusSessionsCompleted,
                    minutes = merged.totalFocusMinutesCompleted
                )
                Log.i(TAG, "Restored lifetime focus stats: sessions=${merged.totalFocusSessionsCompleted}")
            } else {
                Log.i(TAG, "No remote stats backup document found.")
            }
            true
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Failed restoring preferences/stats backup: ${e.javaClass.simpleName}")
            false
        }
    }

    suspend fun backup(uid: String) {
        val currentPrefs = readLocalPreferencesPayload(prefs.settingsSnapshot.first())
        syncPreferencesToCloud(uid, currentPrefs)

        val currentStats = BackupStatsPayload(
            totalFocusSessionsCompleted = sessionPrefs.totalFocusSessionsCompleted.first(),
            totalFocusMinutesCompleted = sessionPrefs.totalFocusMinutesCompleted.first()
        )
        syncStatsToCloud(uid, currentStats)
    }

    private suspend fun readLocalPreferencesPayload(
        snapshot: FocusGuardPreferences.SettingsSnapshot
    ): BackupPreferencesPayload = BackupPreferencesPayload(
        shortsReelsEnabled = snapshot.isShortsReelsBlockEnabled,
        instagramReelsEnabled = snapshot.isInstagramReelsBlockEnabled,
        facebookReelsEnabled = snapshot.isFacebookReelsBlockEnabled,
        youtubeShortsEnabled = snapshot.isYouTubeShortsBlockEnabled,
        incognitoBlockEnabled = snapshot.isIncognitoBlockEnabled,
        blockUnsupportedBrowsersEnabled = snapshot.isBlockUnsupportedBrowsersEnabled,
        adultContentBlockEnabled = snapshot.isAdultContentBlockEnabled,
        showExactMatchedWord = snapshot.showExactMatchedWord,
        autoBlockNewApps = snapshot.isAutoBlockNewAppsEnabled,
        overlayPresetId = snapshot.overlayPresetId,
        overlayDimAlpha = snapshot.overlayDimAlpha,
        customBlockMessage = snapshot.customBlockMessage,
        showBlockMessage = snapshot.showBlockMessage,
        showBlockDetails = snapshot.showBlockDetails,
        blockCountdownSeconds = snapshot.blockCountdownSeconds,
        themeMode = designPrefs.themeMode.first(),
        dialHapticsEnabled = designPrefs.dialHapticsEnabled.first(),
        dialSoundEnabled = designPrefs.dialSoundEnabled.first(),
        mindfulBreathSeconds = prefs.mindfulBreathSeconds.first(),
        sessionSuitcasePackages = sessionPrefs.suitcasePackages.first(),
        dailyQuotesEnabled = snapshot.dailyQuotesEnabled,
        dailyQuotesCategory = snapshot.dailyQuotesCategory.id,
        savedQuoteIds = snapshot.savedQuoteIds
    )

    internal suspend fun syncPreferencesToCloud(uid: String, payload: BackupPreferencesPayload) {
        try {
            backupCollection(uid)
                .document(SyncPaths.DOCUMENT_BACKUP_PREFERENCES)
                .set(payload.toMap(), SetOptions.merge())
                .await()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Failed to sync preferences backup: ${e.javaClass.simpleName}")
        }
    }

    internal suspend fun syncStatsToCloud(uid: String, payload: BackupStatsPayload) {
        try {
            backupCollection(uid)
                .document(SyncPaths.DOCUMENT_BACKUP_STATS)
                .set(payload.toMap(), SetOptions.merge())
                .await()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Failed to sync stats backup: ${e.javaClass.simpleName}")
        }
    }

    fun watchAndSync(
        scope: CoroutineScope,
        uid: String,
        isRestoring: () -> Boolean,
        onSynced: () -> Unit
    ): Job {
        return scope.launch {
            val designFlow = combine(
                designPrefs.themeMode,
                designPrefs.dialHapticsEnabled,
                designPrefs.dialSoundEnabled
            ) { theme, haptics, sound -> Triple(theme, haptics, sound) }

            val prefsJob = launch {
                combine(
                    prefs.settingsSnapshot,
                    prefs.mindfulBreathSeconds,
                    designFlow,
                    sessionPrefs.suitcasePackages
                ) { snapshot, breathSeconds, design, suitcase ->
                    BackupPreferencesPayload(
                        shortsReelsEnabled = snapshot.isShortsReelsBlockEnabled,
                        instagramReelsEnabled = snapshot.isInstagramReelsBlockEnabled,
                        facebookReelsEnabled = snapshot.isFacebookReelsBlockEnabled,
                        youtubeShortsEnabled = snapshot.isYouTubeShortsBlockEnabled,
                        incognitoBlockEnabled = snapshot.isIncognitoBlockEnabled,
                        blockUnsupportedBrowsersEnabled = snapshot.isBlockUnsupportedBrowsersEnabled,
                        adultContentBlockEnabled = snapshot.isAdultContentBlockEnabled,
                        showExactMatchedWord = snapshot.showExactMatchedWord,
                        autoBlockNewApps = snapshot.isAutoBlockNewAppsEnabled,
                        overlayPresetId = snapshot.overlayPresetId,
                        overlayDimAlpha = snapshot.overlayDimAlpha,
                        customBlockMessage = snapshot.customBlockMessage,
                        showBlockMessage = snapshot.showBlockMessage,
                        showBlockDetails = snapshot.showBlockDetails,
                        blockCountdownSeconds = snapshot.blockCountdownSeconds,
                        themeMode = design.first,
                        dialHapticsEnabled = design.second,
                        dialSoundEnabled = design.third,
                        mindfulBreathSeconds = breathSeconds,
                        sessionSuitcasePackages = suitcase,
                        dailyQuotesEnabled = snapshot.dailyQuotesEnabled,
                        dailyQuotesCategory = snapshot.dailyQuotesCategory.id,
                        savedQuoteIds = snapshot.savedQuoteIds
                    )
                }.distinctUntilChanged().drop(1).collect { payload ->
                    if (!isRestoring()) {
                        syncPreferencesToCloud(uid, payload)
                        onSynced()
                    }
                }
            }

            val statsJob = launch {
                combine(
                    sessionPrefs.totalFocusSessionsCompleted,
                    sessionPrefs.totalFocusMinutesCompleted
                ) { sessions, minutes ->
                    BackupStatsPayload(sessions, minutes)
                }.distinctUntilChanged().drop(1).collect { stats ->
                    if (!isRestoring()) {
                        syncStatsToCloud(uid, stats)
                        onSynced()
                    }
                }
            }

            prefsJob.join()
            statsJob.join()
        }
    }

    private suspend fun applyRestoredPreferences(p: BackupPreferencesPayload) {
        // Master toggle sets all 4 keys, so apply per-platform toggles immediately afterward.
        prefs.setShortsReelsBlockEnabled(p.shortsReelsEnabled)
        prefs.setInstagramReelsBlockEnabled(p.instagramReelsEnabled)
        prefs.setFacebookReelsBlockEnabled(p.facebookReelsEnabled)
        prefs.setYouTubeShortsBlockEnabled(p.youtubeShortsEnabled)
        prefs.setIncognitoBlockEnabled(p.incognitoBlockEnabled)
        prefs.setBlockUnsupportedBrowsersEnabled(p.blockUnsupportedBrowsersEnabled)
        prefs.setAdultContentBlockEnabled(p.adultContentBlockEnabled)
        prefs.setShowExactMatchedWord(p.showExactMatchedWord)
        prefs.setAutoBlockNewApps(p.autoBlockNewApps)
        prefs.setOverlayPresetId(p.overlayPresetId)
        prefs.setOverlayDimAlpha(p.overlayDimAlpha)
        prefs.setCustomBlockMessage(p.customBlockMessage)
        prefs.setShowBlockMessage(p.showBlockMessage)
        prefs.setShowBlockDetails(p.showBlockDetails)
        prefs.setBlockCountdownSeconds(p.blockCountdownSeconds)
        prefs.setMindfulBreathSeconds(p.mindfulBreathSeconds)
        designPrefs.setThemeMode(p.themeMode)
        designPrefs.setDialHapticsEnabled(p.dialHapticsEnabled)
        designPrefs.setDialSoundEnabled(p.dialSoundEnabled)
        sessionPrefs.saveSuitcasePackages(BackupPreferencesPayload.sanitizeSuitcase(p.sessionSuitcasePackages))
        prefs.setDailyQuotesEnabled(p.dailyQuotesEnabled)
        prefs.setDailyQuotesCategory(p.dailyQuotesCategory)
        prefs.setSavedQuoteIds(p.savedQuoteIds)
    }
}
