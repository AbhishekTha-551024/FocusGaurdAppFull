package com.focusguard.app.feature.settings.ui
import com.focusguard.app.core.designsystem.icons.FgIcons

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.core.designsystem.theme.focusPageBackground
import com.focusguard.app.core.model.AuthUser
import com.focusguard.app.core.model.ChallengeType
import com.focusguard.app.feature.settings.domain.NoticeUnreadPolicy
import com.focusguard.app.feature.settings.ui.components.*
import com.focusguard.app.security.SupportVerificationResult
import com.focusguard.app.ui.challenge.ChangeChallengeTypeDialog

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onRequestChangeChallenge: (ChallengeType, String, Int) -> Unit,
    onChallengeSuccess: (Context) -> Unit,
    onCancelChallenge: () -> Unit,
    onRefreshPermissions: () -> Unit,
    onConfirmEnableUninstallProtection: (Int) -> Unit,
    onDismissUninstallDurationDialog: () -> Unit,
    onDismissAccountabilityRequiredDialog: () -> Unit,
    onDismissPermissionsRequiredDialog: () -> Unit,
    onConfirmEnablePendingFeed: () -> Unit,
    onDismissPendingFeedWarning: () -> Unit,
    onOpenSupportCodeDialog: () -> Unit,
    onDismissSupportCodeDialog: () -> Unit,
    onVerifySupportCode: (String) -> SupportVerificationResult,
    onApplySupportAction: suspend (SupportVerificationResult.Success) -> Boolean,
    authUser: AuthUser?,
    isAuthLoading: Boolean,
    onSignInWithGoogle: () -> Unit,
    onSignOut: () -> Unit,
    onSendPartnerInvite: (String) -> Unit,
    onAcceptPartnerInvite: (String) -> Unit,
    onDeclinePartnerInvite: (String) -> Unit,
    onConfirmDirectUninstall: () -> Unit,
    onDismissUninstallConfirmDialog: () -> Unit,
    modifier: Modifier = Modifier,
    appearanceViewModel: SettingsAppearanceViewModel = viewModel()
) {
    val context = LocalContext.current
    val c = FocusTheme.colors
    val sp = FocusTheme.spacing
    var showChangeChallengeModal by remember { mutableStateOf(false) }
    var activeInfoDialog by remember { mutableStateOf<SettingsInfoDialog?>(null) }

    val hapticsEnabled by appearanceViewModel.dialHapticsEnabled.collectAsStateWithLifecycle()
    val soundsEnabled by appearanceViewModel.dialSoundEnabled.collectAsStateWithLifecycle()
    val themeMode by appearanceViewModel.themeMode.collectAsStateWithLifecycle()
    val lastReadNoticeVersion by appearanceViewModel.lastReadNoticeVersion.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .focusPageBackground()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = sp.lg, vertical = sp.lg),
        verticalArrangement = Arrangement.spacedBy(sp.xl)
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            color = c.textPrimary,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = sp.sm)
        )

        Column(modifier = Modifier.fillMaxWidth()) {
            SettingsSectionHeader(title = stringResource(R.string.settings_section_shield))
            SettingsProfileHeroCard(
                user = authUser,
                isAuthLoading = isAuthLoading,
                uiState = uiState,
                onSignInWithGoogle = onSignInWithGoogle,
                onSignOut = onSignOut,
                onOpenChallengeSettings = { showChangeChallengeModal = true },
                onRefreshPermissions = onRefreshPermissions
            )
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            SettingsSectionHeader(title = stringResource(R.string.settings_section_experience))
            SettingsGroupCard {
                ThemeSelectorCard(
                    selectedMode = themeMode,
                    onSelectMode = appearanceViewModel::setThemeMode
                )
                SettingsGroupDivider()
                SettingsToggleRow(
                    title = stringResource(R.string.settings_row_haptics_title),
                    subtitle = stringResource(R.string.settings_row_haptics_subtitle),
                    leadingIcon = FgIcons.Vibration,
                    leadingTint = c.accent,
                    leadingBg = c.accentSoft,
                    checked = hapticsEnabled,
                    onCheckedChange = appearanceViewModel::setDialHaptics
                )
                SettingsGroupDivider()
                SettingsToggleRow(
                    title = stringResource(R.string.settings_row_sounds_title),
                    subtitle = stringResource(R.string.settings_row_sounds_subtitle),
                    leadingIcon = FgIcons.SoundWave,
                    leadingTint = c.success,
                    leadingBg = c.successSoft,
                    checked = soundsEnabled,
                    onCheckedChange = appearanceViewModel::setDialSound
                )
            }
        }

        EmergencySupportSection(onOpenSupportCodeDialog = onOpenSupportCodeDialog)

        SettingsInfoSection(
            lastReadNoticeVersion = lastReadNoticeVersion,
            onOpenNotice = {
                appearanceViewModel.markNoticesRead(NoticeUnreadPolicy.latestVersion)
                activeInfoDialog = SettingsInfoDialog.NOTICE
            },
            onOpenFaq = { activeInfoDialog = SettingsInfoDialog.FAQ },
            onOpenFeedback = { activeInfoDialog = SettingsInfoDialog.FEEDBACK },
            onOpenCopyrightReport = { activeInfoDialog = SettingsInfoDialog.COPYRIGHT },
            onOpenAbout = { activeInfoDialog = SettingsInfoDialog.ABOUT }
        )

        Spacer(Modifier.height(sp.xxl))
    }

    when (activeInfoDialog) {
        SettingsInfoDialog.NOTICE -> NoticesDialog(onDismiss = { activeInfoDialog = null })
        SettingsInfoDialog.FAQ -> FaqDialog(onDismiss = { activeInfoDialog = null })
        SettingsInfoDialog.FEEDBACK -> SendFeedbackDialog(onDismiss = { activeInfoDialog = null })
        SettingsInfoDialog.COPYRIGHT -> CopyrightReportDialog(onDismiss = { activeInfoDialog = null })
        SettingsInfoDialog.ABOUT -> AboutDialog(onDismiss = { activeInfoDialog = null })
        null -> Unit
    }

    if (showChangeChallengeModal) {
        ChangeChallengeTypeDialog(
            currentType = uiState.challengeType,
            currentSentence = uiState.commitmentSentence,
            currentDelayHours = uiState.timeDelayHours,
            isUserLoggedIn = uiState.isUserLoggedIn,
            currentUserEmail = uiState.currentUserEmail,
            isAuthLoading = isAuthLoading,
            partnership = uiState.partnership,
            isPartnerInviteLoading = uiState.isPartnerInviteLoading,
            partnerInviteError = uiState.partnerInviteError,
            onSignInWithGoogle = onSignInWithGoogle,
            onSendPartnerInvite = onSendPartnerInvite,
            onConfirmChange = { type, sentence, delay ->
                showChangeChallengeModal = false
                onRequestChangeChallenge(type, sentence, delay)
            },
            onDismiss = { showChangeChallengeModal = false }
        )
    }

    SettingsDialogsContainer(
        context = context,
        uiState = uiState,
        isAuthLoading = isAuthLoading,
        onChallengeSuccess = onChallengeSuccess,
        onCancelChallenge = onCancelChallenge,
        onAcceptPartnerInvite = onAcceptPartnerInvite,
        onDeclinePartnerInvite = onDeclinePartnerInvite,
        onDismissSupportCodeDialog = onDismissSupportCodeDialog,
        onVerifySupportCode = onVerifySupportCode,
        onApplySupportAction = onApplySupportAction,
        onSignInWithGoogle = onSignInWithGoogle,
        onSendPartnerInvite = onSendPartnerInvite,
        onRequestChangeChallenge = onRequestChangeChallenge,
        onDismissAccountabilityRequiredDialog = onDismissAccountabilityRequiredDialog,
        onDismissPermissionsRequiredDialog = onDismissPermissionsRequiredDialog,
        onConfirmEnablePendingFeed = onConfirmEnablePendingFeed,
        onDismissPendingFeedWarning = onDismissPendingFeedWarning,
        onConfirmDirectUninstall = onConfirmDirectUninstall,
        onDismissUninstallConfirmDialog = onDismissUninstallConfirmDialog,
        onConfirmEnableUninstallProtection = onConfirmEnableUninstallProtection,
        onDismissUninstallDurationDialog = onDismissUninstallDurationDialog
    )
}

private enum class SettingsInfoDialog {
    NOTICE,
    FAQ,
    FEEDBACK,
    COPYRIGHT,
    ABOUT
}
