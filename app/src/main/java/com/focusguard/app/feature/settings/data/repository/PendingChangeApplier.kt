package com.focusguard.app.feature.settings.data.repository

import android.content.Context
import android.util.Log
import com.focusguard.app.core.database.entity.EventType
import com.focusguard.app.core.database.entity.PendingChangeEntity
import com.focusguard.app.core.database.entity.SecurityEvent
import com.focusguard.app.core.database.dao.SecurityEventDao
import com.focusguard.app.core.datastore.FocusGuardPreferences
import com.focusguard.app.core.model.ChallengeType
import com.focusguard.app.core.model.ChangeType
import com.focusguard.app.data.repository.MindfulRepository
import com.focusguard.app.data.repository.PartnershipRepository
import com.focusguard.app.feature.appblocker.data.repository.AppBlockerRepositoryImpl
import com.focusguard.app.feature.keywordblocker.data.repository.KeywordBlockerRepositoryImpl
import com.focusguard.app.feature.schedules.data.repository.ScheduleRepositoryImpl
import com.focusguard.app.feature.timelimits.data.repository.TimeLimitRepositoryImpl
import com.focusguard.app.receiver.FocusGuardDeviceAdminReceiver
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "PendingChangeApplier"
private const val PAYLOAD_REMOVE_CHALLENGE = "REMOVE_CHALLENGE"
private const val PAYLOAD_REVOKE_PARTNER = "REVOKE_PARTNER"
private const val PAYLOAD_LAUNCH_UNINSTALL = "LAUNCH_UNINSTALL"

enum class PendingChangeApplyOutcome {
    APPLIED,
    DISCARD,
    RETRYABLE
}

@Singleton
class PendingChangeApplier @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefs: FocusGuardPreferences,
    private val eventDao: SecurityEventDao,
    private val appBlockerRepository: AppBlockerRepositoryImpl,
    private val keywordBlockerRepository: KeywordBlockerRepositoryImpl,
    private val scheduleRepository: ScheduleRepositoryImpl,
    private val timeLimitRepository: TimeLimitRepositoryImpl,
    private val mindfulRepository: MindfulRepository,
    private val protectionRepository: ProtectionRepositoryImpl,
    private val distractionFeedRepository: DistractionFeedRepositoryImpl,
    private val overlaySettingsRepository: OverlaySettingsRepositoryImpl,
    private val partnershipRepository: PartnershipRepository
) {
    suspend fun apply(pendingChange: PendingChangeEntity): PendingChangeApplyOutcome {
        when (pendingChange.changeType) {
            ChangeType.UNKNOWN -> {
                Log.w(TAG, "Unknown or corrupted pending change discarded (id=${pendingChange.id})")
                return PendingChangeApplyOutcome.DISCARD
            }
            ChangeType.UNBLOCK_APP -> {
                appBlockerRepository.unblockAppDirect(pendingChange.targetId)
            }
            ChangeType.DELETE_KEYWORD -> {
                val id = pendingChange.targetId.toLongOrNull() ?: return PendingChangeApplyOutcome.DISCARD
                keywordBlockerRepository.unblockKeywordDirect(id)
            }
            ChangeType.DISABLE_SCHEDULE -> {
                val id = pendingChange.targetId.toLongOrNull() ?: return PendingChangeApplyOutcome.DISCARD
                scheduleRepository.updateScheduleEnabledDirect(id, false)
            }
            ChangeType.DELETE_SCHEDULE -> {
                val id = pendingChange.targetId.toLongOrNull() ?: return PendingChangeApplyOutcome.DISCARD
                scheduleRepository.deleteScheduleDirect(id)
            }
            ChangeType.DISABLE_LIMIT -> {
                timeLimitRepository.removeTimeLimitDirect(pendingChange.targetId)
            }
            ChangeType.LOWER_LIMIT -> {
                val limit = (pendingChange.targetPayload?.toIntOrNull() ?: 60).coerceIn(1, 1440)
                timeLimitRepository.setTimeLimitDirect(pendingChange.targetId, pendingChange.targetName, limit, true)
            }
            ChangeType.CHANGE_CHALLENGE_TYPE -> {
                return applyChallengeTypeChange(pendingChange)
            }
            ChangeType.UNINSTALL_REQUEST -> {
                protectionRepository.setUninstallProtectionEnabled(false, challengeAuthorized = true)
                if (pendingChange.targetPayload == PAYLOAD_LAUNCH_UNINSTALL) {
                    FocusGuardDeviceAdminReceiver.deactivateDeviceAdmin(context)
                }
                logEvent(EventType.UNINSTALL_ATTEMPT, "Uninstall protection disarmed via approved challenge")
            }
            ChangeType.DISABLE_DISTRACTION_FEED -> {
                applyDisableDistractionFeed(pendingChange.targetId)
                logEvent(EventType.APP_UNBLOCKED, "Distraction feed control disabled via approved challenge")
            }
            ChangeType.LOWER_COUNTDOWN -> {
                val newSeconds = (pendingChange.targetPayload?.toIntOrNull() ?: 5).coerceIn(1, 60)
                overlaySettingsRepository.setBlockCountdownSeconds(newSeconds)
                logEvent(EventType.APP_UNBLOCKED, "Block countdown lowered to ${newSeconds}s")
            }
            ChangeType.LOGOUT_REQUEST -> {
                logEvent(EventType.UNINSTALL_ATTEMPT, "Logout request approved via challenge")
            }
            ChangeType.ENABLE_UNINSTALL_PROTECTION -> {
                /* handled interactively via protection setup flow */
            }
            ChangeType.REMOVE_MINDFUL_APP -> {
                mindfulRepository.removeMindfulApp(pendingChange.targetId)
                logEvent(EventType.APP_UNBLOCKED, "Mindful app removed via approved challenge")
            }
            ChangeType.INCREASE_MINDFUL_ALLOWANCE -> {
                val minutes = (pendingChange.targetPayload?.toIntOrNull() ?: 5).coerceIn(1, 120)
                mindfulRepository.updateAllowanceMinutes(pendingChange.targetId, minutes)
            }
        }
        return PendingChangeApplyOutcome.APPLIED
    }

    private suspend fun applyChallengeTypeChange(
        pendingChange: PendingChangeEntity
    ): PendingChangeApplyOutcome {
        val payload = pendingChange.targetPayload ?: return PendingChangeApplyOutcome.DISCARD
        when (payload) {
            PAYLOAD_REMOVE_CHALLENGE -> {
                prefs.setChallengeActive(false)
            }
            PAYLOAD_REVOKE_PARTNER -> {
                val result = partnershipRepository.revokePartnership(pendingChange.targetId)
                if (result.isFailure) return PendingChangeApplyOutcome.RETRYABLE
                prefs.setChallengeActive(false)
                protectionRepository.setUninstallProtectionEnabled(false, challengeAuthorized = true)
                FocusGuardDeviceAdminReceiver.deactivateDeviceAdmin(context)
            }
            else -> {
                val parts = payload.split("|")
                val parsedType = runCatching { ChallengeType.valueOf(parts[0]) }.getOrNull()
                    ?: return PendingChangeApplyOutcome.DISCARD
                prefs.setChallengeType(parsedType)
                if (parts.size >= 3) {
                    prefs.setCommitmentSentence(parts[1])
                    val delayHours = parts[2].toIntOrNull()
                    if (delayHours != null && delayHours > 0) {
                        prefs.setTimeDelayHours(delayHours)
                    }
                }
            }
        }
        return PendingChangeApplyOutcome.APPLIED
    }

    private suspend fun applyDisableDistractionFeed(targetId: String) {
        when (targetId) {
            "instagram" -> distractionFeedRepository.setInstagramReelsBlockEnabled(false)
            "facebook" -> distractionFeedRepository.setFacebookReelsBlockEnabled(false)
            "youtube" -> distractionFeedRepository.setYouTubeShortsBlockEnabled(false)
            "auto_block" -> {
                appBlockerRepository.setAutoBlockNewAppsEnabled(false)
                appBlockerRepository.unblockAllAutoBlockedNewApps()
            }
            "unsupported_browsers" -> distractionFeedRepository.setBlockUnsupportedBrowsersEnabled(false)
            "adult_content" -> distractionFeedRepository.setAdultContentBlockEnabled(false)
            "incognito" -> distractionFeedRepository.setIncognitoBlockEnabled(false)
            "shorts_reels" -> {
                distractionFeedRepository.setShortsReelsBlockEnabled(false)
                distractionFeedRepository.setInstagramReelsBlockEnabled(false)
                distractionFeedRepository.setFacebookReelsBlockEnabled(false)
                distractionFeedRepository.setYouTubeShortsBlockEnabled(false)
            }
            else -> {
                distractionFeedRepository.setInstagramReelsBlockEnabled(false)
                distractionFeedRepository.setFacebookReelsBlockEnabled(false)
                distractionFeedRepository.setYouTubeShortsBlockEnabled(false)
            }
        }
    }

    private suspend fun logEvent(type: EventType, detail: String) {
        try {
            eventDao.insert(SecurityEvent(type = type, detail = detail))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to log security event: ${e.message}")
        }
    }
}
