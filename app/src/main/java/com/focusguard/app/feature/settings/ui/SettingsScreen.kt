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
import com.focusguard.app.domain.model.ThemeMode
import com.focusguard.app.feature.settings.domain.NoticeUnreadPolicy
import com.focusguard.app.feature.settings.ui.components.*
import com.focusguard.app.feature.settings.ui.subpages.SettingsSubPage
import com.focusguard.app.feature.subscription.ui.SettingsProBannerCard
import com.focusguard.app.security.SupportVerificationResult
import com.focusguard.app.ui.challenge.ChangeChallengeTypeDialog

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onOpenSubPage: (SettingsSubPage) -> Unit,
    onOpenPaywall: () -> Unit,
    onRequestChangeChallenge: (ChallengeType, String, Int) -> Unit,
    onRequestRemoveChallenge: () -> Unit = {},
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

    val hapticsEnabled by appearanceViewModel.dialHapticsEnabled.collectAsStateWithLifecycle()
    val soundsEnabled by appearanceViewModel.dialSoundEnabled.collectAsStateWithLifecycle()
    val themeMode by appearanceViewModel.themeMode.collectAsStateWithLifecycle()
    val lastReadNoticeVersion by appearanceViewModel.lastReadNoticeVersion.collectAsStateWithLifecycle()
    val isPro by appearanceViewModel.isPro.collectAsStateWithLifecycle()

    val themeLabel = when (themeMode) {
        ThemeMode.SYSTEM -> stringResource(R.string.settings_theme_system)
        ThemeMode.LIGHT -> stringResource(R.string.settings_theme_light)
        ThemeMode.DARK -> stringResource(R.string.settings_theme_dark)
    }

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

        SettingsProBannerCard(
            isPro = isPro,
            onClick = onOpenPaywall
        )

        Column(modifier = Modifier.fillMaxWidth()) {
            SettingsSectionHeader(title = stringResource(R.string.settings_section_shield))
            SettingsProfileHeroCard(
                user = authUser,
                isAuthLoading = isAuthLoading,
                uiState = uiState,
                onSignInWithGoogle = onSignInWithGoogle,
                onSignOut = onSignOut,
                onOpenChallengeSettings = {
                    when {
                        uiState.isRemoveChallengePending -> onRequestRemoveChallenge()
                        uiState.isChangeChallengePending -> onRequestChangeChallenge(
                            uiState.challengeType,
                            uiState.commitmentSentence,
                            uiState.timeDelayHours
                        )
                        else -> showChangeChallengeModal = true
                    }
                },
                onRefreshPermissions = onRefreshPermissions
            )
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            SettingsSectionHeader(title = stringResource(R.string.settings_section_experience))
            SettingsGroupCard {
                SettingsActionRow(
                    title = stringResource(R.string.settings_theme_title),
                    subtitle = stringResource(R.string.settings_theme_subtitle),
                    leadingIcon = FgIcons.Layers,
                    leadingTint = c.accent,
                    leadingBg = c.accentSoft,
                    trailingValue = themeLabel,
                    onClick = { onOpenSubPage(SettingsSubPage.THEME) }
                )
                SettingsGroupDivider()
                SettingsActionRow(
                    title = stringResource(R.string.settings_sound_page_title),
                    subtitle = stringResource(R.string.settings_sound_page_subtitle),
                    leadingIcon = FgIcons.SoundWave,
                    leadingTint = c.success,
                    leadingBg = c.successSoft,
                    onClick = { onOpenSubPage(SettingsSubPage.SOUND) }
                )
                SettingsGroupDivider()
                SettingsActionRow(
                    title = stringResource(R.string.overlay_settings_title),
                    subtitle = stringResource(R.string.overlay_settings_subtitle),
                    leadingIcon = FgIcons.Wallpaper,
                    leadingTint = c.warning,
                    leadingBg = c.warningSoft,
                    onClick = { onOpenSubPage(SettingsSubPage.OVERLAY) }
                )
            }
        }

        EmergencySupportSection(onOpenSupportCodeDialog = onOpenSupportCodeDialog)

        SettingsInfoSection(
            lastReadNoticeVersion = lastReadNoticeVersion,
            onOpenNotice = {
                appearanceViewModel.markNoticesRead(NoticeUnreadPolicy.latestVersion)
                onOpenSubPage(SettingsSubPage.NOTICE)
            },
            onOpenFaq = { onOpenSubPage(SettingsSubPage.FAQ) },
            onOpenFeedback = { onOpenSubPage(SettingsSubPage.FEEDBACK) },
            onOpenCopyrightReport = { onOpenSubPage(SettingsSubPage.COPYRIGHT) },
            onOpenAbout = { onOpenSubPage(SettingsSubPage.ABOUT) }
        )

        Spacer(Modifier.height(sp.xxl))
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
