package com.focusguard.app.sync

import com.focusguard.app.domain.model.QuoteCategory
import com.focusguard.app.domain.model.ThemeMode
import com.focusguard.app.domain.policy.MindfulTimingPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PreferencesAndStatsSyncTest {

    @Test
    fun preferencesPayload_roundTripSerialization_preservesAllSyncedFields() {
        val original = BackupPreferencesPayload(
            shortsReelsEnabled = true,
            instagramReelsEnabled = true,
            facebookReelsEnabled = false,
            youtubeShortsEnabled = true,
            incognitoBlockEnabled = true,
            blockUnsupportedBrowsersEnabled = true,
            adultContentBlockEnabled = true,
            showExactMatchedWord = false,
            autoBlockNewApps = true,
            overlayPresetId = 3,
            overlayDimAlpha = 0.72f,
            customBlockMessage = "Stay on track",
            showBlockMessage = false,
            showBlockDetails = true,
            blockCountdownSeconds = 12,
            themeMode = ThemeMode.DARK,
            dialHapticsEnabled = false,
            dialSoundEnabled = true,
            mindfulBreathSeconds = 10,
            sessionSuitcasePackages = setOf("com.android.phone", "com.whatsapp"),
            dailyQuotesEnabled = true,
            dailyQuotesCategory = QuoteCategory.POSITIVITY.id,
            savedQuoteIds = setOf("q1", "q2")
        )

        val map = original.toMap(updatedAtMs = 123456L)
        assertEquals(123456L, map[SyncPaths.FIELD_UPDATED_AT])

        val restored = BackupPreferencesPayload.fromMap(map)
        assertEquals(original, restored)
    }

    @Test
    fun preferencesPayload_fromMap_clampsAndSanitizesSuitcaseAndNaN() {
        val raw = mapOf<String, Any?>(
            SyncPaths.FIELD_OVERLAY_PRESET_ID to -4,
            SyncPaths.FIELD_OVERLAY_DIM_ALPHA to Double.NaN,
            SyncPaths.FIELD_CUSTOM_BLOCK_MESSAGE to "  " + "x".repeat(200) + "  ",
            SyncPaths.FIELD_BLOCK_COUNTDOWN_SECONDS to 99,
            SyncPaths.FIELD_MINDFUL_BREATH_SECONDS to 999,
            SyncPaths.FIELD_SESSION_SUITCASE_PACKAGES to listOf(
                "com.android.settings",
                "com.android.vending",
                "com.a",
                "COM.B",
                "com.c",
                "com.d",
                ""
            )
        )
        val fallback = BackupPreferencesPayload(overlayDimAlpha = 0.65f)

        val restored = BackupPreferencesPayload.fromMap(raw, fallback = fallback)
        assertEquals(0, restored.overlayPresetId)
        assertEquals(0.65f, restored.overlayDimAlpha, 0.001f)
        assertEquals(120, restored.customBlockMessage.length)
        assertEquals(30, restored.blockCountdownSeconds)
        assertEquals(MindfulTimingPolicy.breathSecondsRange.last, restored.mindfulBreathSeconds)
        assertEquals(setOf("com.a", "com.b", "com.c"), restored.sessionSuitcasePackages)
    }

    @Test
    fun preferencesPayload_partialDoc_preservesExistingLocalFallbackValues() {
        val local = BackupPreferencesPayload(
            shortsReelsEnabled = true,
            incognitoBlockEnabled = true,
            themeMode = ThemeMode.DARK,
            blockCountdownSeconds = 15
        )
        val partialCloud = mapOf<String, Any?>(
            SyncPaths.FIELD_ADULT_CONTENT_BLOCK_ENABLED to true
        )

        val restored = BackupPreferencesPayload.fromMap(partialCloud, fallback = local)
        assertTrue(restored.shortsReelsEnabled)
        assertTrue(restored.incognitoBlockEnabled)
        assertTrue(restored.adultContentBlockEnabled)
        assertEquals(ThemeMode.DARK, restored.themeMode)
        assertEquals(15, restored.blockCountdownSeconds)
    }

    @Test
    fun mergeForRestore_enforcesLocalStrongerWhenChallengeActive() {
        val local = BackupPreferencesPayload(
            shortsReelsEnabled = true,
            adultContentBlockEnabled = true,
            blockCountdownSeconds = 20,
            mindfulBreathSeconds = 18
        )
        val weakerCloud = BackupPreferencesPayload(
            shortsReelsEnabled = false,
            adultContentBlockEnabled = false,
            incognitoBlockEnabled = true,
            blockCountdownSeconds = 5,
            mindfulBreathSeconds = 6
        )

        val mergedActive = BackupPreferencesPayload.mergeForRestore(local, weakerCloud, isChallengeActive = true)
        assertTrue(mergedActive.shortsReelsEnabled)
        assertTrue(mergedActive.adultContentBlockEnabled)
        assertTrue(mergedActive.incognitoBlockEnabled)
        assertEquals(20, mergedActive.blockCountdownSeconds)
        assertEquals(18, mergedActive.mindfulBreathSeconds)

        val mergedInactive = BackupPreferencesPayload.mergeForRestore(local, weakerCloud, isChallengeActive = false)
        assertFalse(mergedInactive.shortsReelsEnabled)
        assertEquals(5, mergedInactive.blockCountdownSeconds)
    }

    @Test
    fun statsPayload_mergeUsesMaxOfLocalAndCloud() {
        val local = BackupStatsPayload(totalFocusSessionsCompleted = 14, totalFocusMinutesCompleted = 320L)
        val cloud = BackupStatsPayload(totalFocusSessionsCompleted = 20, totalFocusMinutesCompleted = 290L)

        val merged = BackupStatsPayload.merge(local, cloud)
        assertEquals(20, merged.totalFocusSessionsCompleted)
        assertEquals(320L, merged.totalFocusMinutesCompleted)

        val roundTrip = BackupStatsPayload.fromMap(merged.toMap(updatedAtMs = 999L))
        assertEquals(merged, roundTrip)
    }

    @Test
    fun mergeForRestore_unionsSavedQuoteIdsRegardlessOfChallengeState() {
        val local = BackupPreferencesPayload(
            dailyQuotesEnabled = false,
            dailyQuotesCategory = QuoteCategory.PRODUCTIVITY.id,
            savedQuoteIds = setOf("local_1", "shared")
        )
        val cloud = BackupPreferencesPayload(
            dailyQuotesEnabled = true,
            dailyQuotesCategory = QuoteCategory.INNER_PEACE.id,
            savedQuoteIds = setOf("cloud_1", "shared")
        )

        val mergedInactive = BackupPreferencesPayload.mergeForRestore(local, cloud, isChallengeActive = false)
        assertTrue(mergedInactive.dailyQuotesEnabled)
        assertEquals(QuoteCategory.INNER_PEACE.id, mergedInactive.dailyQuotesCategory)
        assertEquals(setOf("local_1", "cloud_1", "shared"), mergedInactive.savedQuoteIds)

        val mergedActive = BackupPreferencesPayload.mergeForRestore(local, cloud, isChallengeActive = true)
        assertEquals(setOf("local_1", "cloud_1", "shared"), mergedActive.savedQuoteIds)
    }

    @Test
    fun serializedPayloads_strictlyExcludeLocalUrisAndSecurityLocks() {
        val prefsKeys = BackupPreferencesPayload().toMap().keys
        val statsKeys = BackupStatsPayload().toMap().keys
        val allKeys = prefsKeys + statsKeys

        val forbiddenKeys = listOf(
            "overlayWallpaperPath",
            "overlay_wallpaper_path",
            "reviewedPackages",
            "reviewed_packages",
            "isUninstallProtectionEnabled",
            "uninstallProtectionExpiryTimestamp",
            "sessionLockActive",
            "sessionEndTimeMs",
            "emergencyParachutesCount",
            "authIdToken",
            "pendingChanges"
        )
        for (forbidden in forbiddenKeys) {
            assertFalse("Forbidden key $forbidden must not be synced", allKeys.contains(forbidden))
        }
        assertTrue(allKeys.contains(SyncPaths.FIELD_SHORTS_REELS_BLOCK_ENABLED))
        assertTrue(allKeys.contains(SyncPaths.FIELD_TOTAL_FOCUS_SESSIONS_COMPLETED))
    }
}
