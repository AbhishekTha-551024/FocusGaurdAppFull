package com.focusguard.app.feature.settings.ui

import com.focusguard.app.core.model.ChallengeType
import com.focusguard.app.core.model.ChangeType
import com.focusguard.app.core.database.entity.PartnershipEntity
import com.focusguard.app.core.model.ActiveChallengeState
import com.focusguard.app.data.repository.ProtectionPermissionStatus
import com.focusguard.app.domain.model.QuoteCategory
import com.focusguard.app.domain.policy.DelayChallengePolicy

/**
 * Immutable UI State for FocusGuard Settings screen.
 */
data class SettingsUiState(
    val isInitialSettingsSnapshotLoaded: Boolean = false,
    val challengeType: ChallengeType = ChallengeType.TYPING,
    val commitmentSentence: String = "",
    val timeDelayHours: Int = 24,
    val isChallengeActive: Boolean = false,
    val isUninstallProtectionEnabled: Boolean = false,
    val uninstallProtectionExpiryTimestamp: Long = 0L,
    val uninstallProtectionDays: Int = 0,
    val remainingProtectionDays: Long = 0L,
    val isShortsReelsBlockEnabled: Boolean = false,
    val isInstagramReelsBlockEnabled: Boolean = false,
    val isFacebookReelsBlockEnabled: Boolean = false,
    val isYouTubeShortsBlockEnabled: Boolean = false,
    val isAutoBlockNewAppsEnabled: Boolean = false,
    val isIncognitoBlockEnabled: Boolean = false,
    val isBlockUnsupportedBrowsersEnabled: Boolean = false,
    val isAdultContentBlockEnabled: Boolean = false,
    val showExactMatchedWord: Boolean = false,
    val isAntiCloningShieldEnabled: Boolean = true,
    val activeChallenge: ActiveChallengeState? = null,
    val showUninstallDurationDialog: Boolean = false,
    val showDeviceAdminRequiredDialog: Boolean = false,
    val showAccountabilityRequiredDialog: Boolean = false,
    val showUninstallConfirmDialog: Boolean = false,
    val accountabilityRequiredFeature: String = "Uninstall Protection",
    val pendingFeedWarning: String? = null,
    val permissionsRequiredFeature: String? = null,
    // Support Secret Code System
    val deviceId: String = "",
    val showSupportCodeDialog: Boolean = false,
    val supportCooldownSeconds: Long = 0L,
    val permissionStatus: ProtectionPermissionStatus = ProtectionPermissionStatus(),
    // Overlay Wallpaper
    val overlayWallpaperPath: String = "",
    val overlayPresetId: Int = 0,
    val overlayDimAlpha: Float = 0.55f,
    val hasCustomWallpaper: Boolean = false,
    val showBlockMessage: Boolean = true,
    val showBlockDetails: Boolean = true,
    // Block Overlay Behavior & Customization
    val customBlockMessage: String = "",
    val blockCountdownSeconds: Int = 5,
    val dailyQuotesEnabled: Boolean = false,
    val dailyQuotesCategory: QuoteCategory = QuoteCategory.PRODUCTIVITY,
    val savedQuoteIds: Set<String> = emptySet(),
    // Accountability Partner & Firebase Auth
    val currentUserEmail: String? = null,
    val isUserLoggedIn: Boolean = false,
    val showAuthDialog: Boolean = false,
    val isAuthLoading: Boolean = false,
    val authErrorMessage: String? = null,
    val partnership: PartnershipEntity? = null,
    val pendingIncomingInvite: PartnershipEntity? = null,
    val isPartnerInviteLoading: Boolean = false,
    val partnerInviteError: String? = null,
    val isSignOutLocked: Boolean = false,
    val signOutLockReason: String? = null,
    val pendingFeedDisableIds: Set<String> = emptySet(),
    val pendingDelayKeys: Set<String> = emptySet()
) {
    val isRemoveChallengePending: Boolean
        get() = DelayChallengePolicy.pendingKey(ChangeType.CHANGE_CHALLENGE_TYPE, "remove_challenge") in pendingDelayKeys

    val isChangeChallengePending: Boolean
        get() = DelayChallengePolicy.pendingKey(ChangeType.CHANGE_CHALLENGE_TYPE, "challenge_type") in pendingDelayKeys

    val isUninstallProtectionDisablePending: Boolean
        get() = DelayChallengePolicy.pendingKey(ChangeType.UNINSTALL_REQUEST, "uninstall_protection") in pendingDelayKeys

    val isUninstallAppPending: Boolean
        get() = DelayChallengePolicy.pendingKey(ChangeType.UNINSTALL_REQUEST, "uninstall_app") in pendingDelayKeys

    val isLowerCountdownPending: Boolean
        get() = DelayChallengePolicy.pendingKey(ChangeType.LOWER_COUNTDOWN, "countdown_seconds") in pendingDelayKeys

    val activeChallengeType: ChallengeType
        get() {
            val active = activeChallenge ?: return challengeType
            if (active.changeType == ChangeType.DISABLE_DISTRACTION_FEED &&
                active.targetId in pendingFeedDisableIds
            ) {
                return ChallengeType.DELAY
            }
            return DelayChallengePolicy.resolveEffectiveChallengeType(challengeType, active, pendingDelayKeys)
        }
}
