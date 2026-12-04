package com.focusguard.app.feature.settings.ui.subpages

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
import com.focusguard.app.domain.policy.ProFeatureGatePolicy
import com.focusguard.app.feature.settings.ui.SettingsUiState
import com.focusguard.app.feature.settings.ui.components.SettingsGroupCard
import com.focusguard.app.feature.settings.ui.components.SettingsGroupDivider
import com.focusguard.app.feature.settings.ui.components.SettingsSectionHeader
import com.focusguard.app.feature.settings.ui.components.SettingsToggleRow
import com.focusguard.app.ui.challenge.AccountabilityChallengeDialog

@Composable
fun OverlaySettingsScreen(
    uiState: SettingsUiState,
    isPro: Boolean,
    wallpaperBitmap: Bitmap?,
    previewWallpaperBitmap: Bitmap?,
    wallpaperError: String?,
    onDismissWallpaperError: () -> Unit,
    onToggleShowMessage: (Boolean) -> Unit,
    onToggleShowDetails: (Boolean) -> Unit,
    onSaveCustomMessage: (String) -> Unit,
    onPickWallpaper: (Uri) -> Unit,
    onPreviewWallpaper: (Uri) -> Unit,
    onClearPreviewWallpaper: () -> Unit,
    onRemoveWallpaper: () -> Unit,
    onSelectPreset: (Int) -> Unit,
    onDimAlphaChange: (Float) -> Unit,
    onSetCountdown: (Int) -> Unit,
    onToggleDailyQuotes: (Boolean) -> Unit = {},
    onSelectQuoteCategory: (QuoteCategory) -> Unit = {},
    onPreviewOverlay: (Int, Float, String) -> Unit,
    onApplyProDraft: (Uri?, Boolean, Int, Float, Boolean, Boolean, String, Boolean, QuoteCategory) -> Unit,
    onOpenPaywall: () -> Unit,
    onChallengeSuccess: (Context) -> Unit = {},
    onCancelChallenge: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val c = FocusTheme.colors
    val r = FocusTheme.radii
    val sp = FocusTheme.spacing

    var customMessageDraft by rememberSaveable(uiState.customBlockMessage) { mutableStateOf(uiState.customBlockMessage) }
    var draftPresetId by rememberSaveable(uiState.overlayPresetId) { mutableIntStateOf(uiState.overlayPresetId) }
    var draftDimAlpha by rememberSaveable(uiState.overlayDimAlpha) { mutableFloatStateOf(uiState.overlayDimAlpha) }
    var draftQuotesEnabled by rememberSaveable(uiState.dailyQuotesEnabled) { mutableStateOf(uiState.dailyQuotesEnabled) }
    var draftQuotesCategory by rememberSaveable(uiState.dailyQuotesCategory) { mutableStateOf(uiState.dailyQuotesCategory) }
    var draftWallpaperUri by remember { mutableStateOf<Uri?>(null) }
    var draftWallpaperRemoved by rememberSaveable { mutableStateOf(false) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            if (isPro) onPickWallpaper(uri)
            else {
                draftWallpaperUri = uri
                draftWallpaperRemoved = false
                onPreviewWallpaper(uri)
            }
        }
    }

    val effectiveHasWallpaper = when {
        isPro -> uiState.hasCustomWallpaper
        draftWallpaperRemoved -> false
        draftWallpaperUri != null -> true
        else -> uiState.hasCustomWallpaper
    }
    val effectiveBitmap = when {
        isPro -> wallpaperBitmap
        draftWallpaperRemoved -> null
        previewWallpaperBitmap != null -> previewWallpaperBitmap
        else -> wallpaperBitmap
    }
    val effectivePresetId = if (isPro) uiState.overlayPresetId else draftPresetId
    val effectiveDimAlpha = if (isPro) uiState.overlayDimAlpha else draftDimAlpha
    val effectiveQuotesEnabled = if (isPro) uiState.dailyQuotesEnabled else draftQuotesEnabled
    val effectiveQuotesCategory = if (isPro) uiState.dailyQuotesCategory else draftQuotesCategory

    val liveAppearance = OverlayAppearance(
        showMessage = uiState.showBlockMessage,
        showDetails = uiState.showBlockDetails,
        customMessage = customMessageDraft.takeIf { it.isNotBlank() },
        wallpaperPath = if (effectiveHasWallpaper) "preview" else null,
        dimAlpha = effectiveDimAlpha,
        presetId = effectivePresetId,
        dailyQuotesEnabled = effectiveQuotesEnabled,
        dailyQuotesCategory = effectiveQuotesCategory
    )

    val requiresProToSave = ProFeatureGatePolicy.requiresProToSaveOverlay(
        isPro = isPro,
        hasCustomWallpaper = effectiveHasWallpaper,
        presetId = effectivePresetId,
        dimAlpha = effectiveDimAlpha,
        customMessage = customMessageDraft,
        dailyQuotesEnabled = effectiveQuotesEnabled,
        dailyQuotesCategory = effectiveQuotesCategory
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
            if (!isPro) {
                Surface(shape = RoundedCornerShape(r.tile), color = c.accentSoft, border = BorderStroke(1.dp, c.accentBorder), modifier = Modifier.fillMaxWidth()) {
                    Text(text = stringResource(R.string.overlay_preview_mode_banner), color = c.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp))
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(sp.sm)) {
                OverlayLivePreview(appearance = liveAppearance, wallpaperBitmap = effectiveBitmap, countdownSeconds = uiState.blockCountdownSeconds)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(sp.sm)) {
                    OutlinedButton(
                        onClick = { onPreviewOverlay(effectivePresetId, effectiveDimAlpha, customMessageDraft) },
                        shape = RoundedCornerShape(r.tile),
                        border = BorderStroke(1.dp, c.borderStrong),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(painter = painterResource(id = FgIcons.Visibility), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(text = stringResource(R.string.overlay_preview_on_screen_cta), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                    Button(
                        onClick = {
                            if (requiresProToSave) onOpenPaywall() else {
                                onApplyProDraft(draftWallpaperUri, draftWallpaperRemoved, effectivePresetId, effectiveDimAlpha, uiState.showBlockMessage, uiState.showBlockDetails, customMessageDraft, effectiveQuotesEnabled, effectiveQuotesCategory)
                                draftWallpaperUri = null; draftWallpaperRemoved = false
                                Toast.makeText(context, context.getString(R.string.overlay_saved_toast), Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                        shape = RoundedCornerShape(r.tile),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(text = stringResource(if (requiresProToSave) R.string.overlay_save_apply_pro_cta else R.string.overlay_save_apply_cta), fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }

            OverlayDailyQuotesCard(
                enabled = effectiveQuotesEnabled,
                selectedCategory = effectiveQuotesCategory,
                savedCount = uiState.savedQuoteIds.size,
                isPro = isPro,
                onToggleEnabled = { enabled ->
                    if (isPro) onToggleDailyQuotes(enabled) else draftQuotesEnabled = enabled
                },
                onSelectCategory = { category ->
                    if (isPro) {
                        onSelectQuoteCategory(category)
                    } else {
                        draftQuotesCategory = category
                        if (ProFeatureGatePolicy.requiresProForQuoteCategorySave(false, category, effectiveQuotesEnabled)) {
                            onOpenPaywall()
                        }
                    }
                }
            )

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

            OverlayMessageEditorCard(
                draft = customMessageDraft,
                savedMessage = uiState.customBlockMessage,
                isPro = isPro,
                onDraftChange = { customMessageDraft = it },
                onSaveMessage = { msg ->
                    if (isPro || msg.isBlank()) onSaveCustomMessage(msg) else onOpenPaywall()
                }
            )

            OverlayWallpaperControlsCard(
                hasCustomWallpaper = effectiveHasWallpaper,
                presetId = effectivePresetId,
                dimAlpha = effectiveDimAlpha,
                wallpaperError = wallpaperError,
                onDismissError = onDismissWallpaperError,
                onPickImage = {
                    galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onRemoveImage = {
                    if (isPro) onRemoveWallpaper()
                    else {
                        draftWallpaperUri = null
                        draftWallpaperRemoved = true
                        onClearPreviewWallpaper()
                    }
                },
                onSelectPreset = { id -> if (isPro) onSelectPreset(id) else draftPresetId = id },
                onDimAlphaChange = { alpha -> if (isPro) onDimAlphaChange(alpha) else draftDimAlpha = alpha }
            )

            OverlayCountdownSection(
                blockCountdownSeconds = uiState.blockCountdownSeconds,
                isLowerCountdownPending = uiState.isLowerCountdownPending,
                isChallengeActive = uiState.isChallengeActive,
                onSetCountdown = onSetCountdown
            )

            Spacer(Modifier.height(sp.lg))
        }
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
