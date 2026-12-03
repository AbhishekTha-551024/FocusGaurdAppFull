package com.focusguard.app.feature.settings.ui.subpages

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import com.focusguard.app.ui.challenge.AccountabilityChallengeDialog
import com.focusguard.app.ui.challenge.PendingRequestedBadge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.icons.FgIcons
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.domain.model.OverlayAppearance
import com.focusguard.app.domain.model.QuoteCategory
import com.focusguard.app.feature.settings.ui.SettingsUiState
import com.focusguard.app.feature.settings.ui.components.OverlayCountdownDialog
import com.focusguard.app.feature.settings.ui.components.OverlayCountdownIncreaseWarningDialog
import com.focusguard.app.feature.settings.ui.components.SettingsGroupCard
import com.focusguard.app.feature.settings.ui.components.SettingsGroupDivider
import com.focusguard.app.feature.settings.ui.components.SettingsSectionHeader
import com.focusguard.app.feature.settings.ui.components.SettingsToggleRow

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OverlaySettingsScreen(
    uiState: SettingsUiState,
    wallpaperBitmap: Bitmap?,
    wallpaperError: String?,
    onDismissWallpaperError: () -> Unit,
    onToggleShowMessage: (Boolean) -> Unit,
    onToggleShowDetails: (Boolean) -> Unit,
    onSaveCustomMessage: (String) -> Unit,
    onPickWallpaper: (Uri) -> Unit,
    onRemoveWallpaper: () -> Unit,
    onSelectPreset: (Int) -> Unit,
    onDimAlphaChange: (Float) -> Unit,
    onSetCountdown: (Int) -> Unit,
    onToggleDailyQuotes: (Boolean) -> Unit = {},
    onSelectQuoteCategory: (QuoteCategory) -> Unit = {},
    onPreviewOverlay: () -> Unit,
    onChallengeSuccess: (Context) -> Unit = {},
    onCancelChallenge: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val c = FocusTheme.colors
    val r = FocusTheme.radii
    val sp = FocusTheme.spacing

    var customMessageDraft by rememberSaveable(uiState.customBlockMessage) {
        mutableStateOf(uiState.customBlockMessage)
    }
    var showCountdownDialog by rememberSaveable { mutableStateOf(false) }
    var pendingCountdownIncrease by rememberSaveable { mutableStateOf<Int?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickWallpaper(uri)
    }

    val liveAppearance = OverlayAppearance(
        showMessage = uiState.showBlockMessage,
        showDetails = uiState.showBlockDetails,
        customMessage = customMessageDraft.takeIf { it.isNotBlank() },
        wallpaperPath = uiState.overlayWallpaperPath.takeIf { it.isNotBlank() },
        dimAlpha = uiState.overlayDimAlpha,
        presetId = uiState.overlayPresetId,
        dailyQuotesEnabled = uiState.dailyQuotesEnabled,
        dailyQuotesCategory = uiState.dailyQuotesCategory
    )

    SettingsSubPageScaffold(
        title = stringResource(R.string.overlay_settings_title),
        subtitle = stringResource(R.string.overlay_settings_subtitle),
        onBack = onBack
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(sp.lg),
            verticalArrangement = Arrangement.spacedBy(sp.lg)
        ) {
            // (e) Live Preview at the top + "Preview on screen" button
            Column(verticalArrangement = Arrangement.spacedBy(sp.sm)) {
                OverlayLivePreview(
                    appearance = liveAppearance,
                    wallpaperBitmap = wallpaperBitmap,
                    countdownSeconds = uiState.blockCountdownSeconds
                )
                Button(
                    onClick = onPreviewOverlay,
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                    shape = RoundedCornerShape(r.tile),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(painter = painterResource(id = FgIcons.Visibility), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(text = stringResource(R.string.overlay_preview_on_screen_cta), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Daily Quotes & Affirmations
            OverlayDailyQuotesCard(
                enabled = uiState.dailyQuotesEnabled,
                selectedCategory = uiState.dailyQuotesCategory,
                savedCount = uiState.savedQuoteIds.size,
                onToggleEnabled = onToggleDailyQuotes,
                onSelectCategory = onSelectQuoteCategory
            )

            // (a) & (b) Message and Details toggles
            Column(modifier = Modifier.fillMaxWidth()) {
                SettingsSectionHeader(title = stringResource(R.string.overlay_visibility_section))
                SettingsGroupCard {
                    SettingsToggleRow(
                        title = stringResource(R.string.overlay_show_message_title),
                        subtitle = stringResource(R.string.overlay_show_message_subtitle),
                        leadingIcon = FgIcons.Shield,
                        leadingTint = c.accent,
                        leadingBg = c.accentSoft,
                        checked = uiState.showBlockMessage,
                        onCheckedChange = onToggleShowMessage
                    )
                    SettingsGroupDivider()
                    SettingsToggleRow(
                        title = stringResource(R.string.overlay_show_details_title),
                        subtitle = stringResource(R.string.overlay_show_details_subtitle),
                        leadingIcon = FgIcons.Info,
                        leadingTint = c.success,
                        leadingBg = c.successSoft,
                        checked = uiState.showBlockDetails,
                        onCheckedChange = onToggleShowDetails
                    )
                }
            }

            // (c) Custom Message Input
            OverlayMessageEditorCard(
                draft = customMessageDraft,
                savedMessage = uiState.customBlockMessage,
                onDraftChange = { customMessageDraft = it },
                onSaveMessage = onSaveCustomMessage
            )

            // (d) Wallpaper Image + Presets + Dim Scrim
            OverlayWallpaperControlsCard(
                hasCustomWallpaper = uiState.hasCustomWallpaper,
                presetId = uiState.overlayPresetId,
                dimAlpha = uiState.overlayDimAlpha,
                wallpaperError = wallpaperError,
                onDismissError = onDismissWallpaperError,
                onPickImage = {
                    galleryLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onRemoveImage = onRemoveWallpaper,
                onSelectPreset = onSelectPreset,
                onDimAlphaChange = onDimAlphaChange
            )

            // Countdown Timing
            Surface(
                shape = RoundedCornerShape(r.card),
                color = c.surface1,
                border = BorderStroke(1.dp, c.borderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (uiState.isLowerCountdownPending) {
                            onSetCountdown((uiState.blockCountdownSeconds - 1).coerceAtLeast(1))
                        } else {
                            showCountdownDialog = true
                        }
                    }
            ) {
                Row(
                    modifier = Modifier.padding(sp.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(sp.sm),
                            verticalArrangement = Arrangement.spacedBy(sp.xxs)
                        ) {
                            Text(
                                text = stringResource(R.string.overlay_countdown_title),
                                color = c.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                            if (uiState.isLowerCountdownPending) {
                                PendingRequestedBadge(
                                    onClick = { onSetCountdown((uiState.blockCountdownSeconds - 1).coerceAtLeast(1)) },
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.overlay_countdown_value, uiState.blockCountdownSeconds),
                            color = c.textSecondary,
                            fontSize = 12.5.sp
                        )
                    }
                    Icon(
                        painter = painterResource(id = FgIcons.ChevronRight),
                        contentDescription = null,
                        tint = c.textMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(Modifier.height(sp.lg))
        }
    }

    if (showCountdownDialog) {
        OverlayCountdownDialog(
            currentSeconds = uiState.blockCountdownSeconds,
            onSelectCountdown = { sec ->
                if (sec > uiState.blockCountdownSeconds) {
                    pendingCountdownIncrease = sec
                } else {
                    onSetCountdown(sec)
                    showCountdownDialog = false
                }
            },
            onDismiss = { showCountdownDialog = false }
        )
    }

    pendingCountdownIncrease?.let { targetSec ->
        OverlayCountdownIncreaseWarningDialog(
            currentSeconds = uiState.blockCountdownSeconds,
            targetSeconds = targetSec,
            isChallengeActive = uiState.isChallengeActive,
            onConfirm = {
                onSetCountdown(targetSec)
                pendingCountdownIncrease = null
                showCountdownDialog = false
            },
            onDismiss = { pendingCountdownIncrease = null }
        )
    }

    uiState.activeChallenge?.let { challenge ->
        AccountabilityChallengeDialog(
            challenge = challenge,
            challengeType = uiState.activeChallengeType,
            commitmentSentence = uiState.commitmentSentence,
            partnerEmail = uiState.partnership?.partnerEmail,
            onTypingConfirm = { onChallengeSuccess(context) },
            onCancel = onCancelChallenge
        )
    }
}
