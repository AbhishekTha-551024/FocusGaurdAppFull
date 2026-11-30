package com.focusguard.app.feature.session.ui
import com.focusguard.app.core.designsystem.icons.FgIcons
import androidx.compose.ui.res.painterResource

import androidx.activity.compose.BackHandler
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.components.HoldToLockButton
import com.focusguard.app.core.designsystem.components.dial.FocusDial
import com.focusguard.app.core.designsystem.components.dial.FocusDialFineTuneDialog
import com.focusguard.app.core.designsystem.components.dial.FocusDialGeometry
import com.focusguard.app.core.designsystem.feedback.LocalFocusFeedback
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.core.designsystem.theme.FocusTimeMediumStyle
import com.focusguard.app.core.designsystem.theme.focusPageBackground
import com.focusguard.app.core.model.AppInfo
import com.focusguard.app.domain.policy.AllowedAppPreset
import com.focusguard.app.feature.session.ui.components.*
import com.focusguard.app.ui.components.AccessibilityDisclosureDialog
import com.focusguard.app.ui.components.FeaturePermissionsDialog
import com.focusguard.app.ui.components.rememberOverlayAndAccessibilityPermissionState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DeepFocusScreen(
    sessionState: SessionUiState,
    availableApps: List<AppInfo>,
    onSelectDuration: (Int) -> Unit,
    onOpenPacking: () -> Unit,
    onClosePacking: () -> Unit,
    onStartSession: () -> Unit,
    onTogglePackageInSuitcase: (String) -> Unit,
    onQuickPackUtilities: (List<AppInfo>) -> Unit,
    onSearchSuitcaseQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    onApplyPreset: (AllowedAppPreset) -> Unit = { preset ->
        if (preset == AllowedAppPreset.STUDY) onQuickPackUtilities(availableApps)
    },
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val feedback = LocalFocusFeedback.current
    val currentMins = sessionState.selectedDurationMinutes.coerceIn(1, 720)

    LaunchedEffect(Unit) {
        feedback?.warmup()
    }

    val permissionState = rememberOverlayAndAccessibilityPermissionState(context)
    var showPermissionsDialog by remember { mutableStateOf(false) }
    var showDisclosureDialog by remember { mutableStateOf(false) }
    var showFineTuneDialog by remember { mutableStateOf(false) }

    val projectedEndTime = remember(currentMins) {
        val end = System.currentTimeMillis() + (currentMins * 60 * 1000L)
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(end))
    }

    if (showFineTuneDialog) {
        FocusDialFineTuneDialog(
            initialMinutes = currentMins,
            onConfirm = { picked ->
                onSelectDuration(picked)
                showFineTuneDialog = false
            },
            onDismiss = { showFineTuneDialog = false }
        )
    }

    if (sessionState.showPackingDialog && !sessionState.isActive) {
        BackHandler(onBack = onClosePacking)
        SuitcasePackingDialog(
            availableApps = availableApps,
            essentialApps = sessionState.essentialApps,
            packedPackages = sessionState.packedPackages,
            searchQuery = sessionState.searchQuery,
            onSearchQueryChange = onSearchSuitcaseQueryChange,
            onTogglePackage = onTogglePackageInSuitcase,
            onApplyPreset = onApplyPreset,
            onDismiss = onClosePacking
        )
        return
    }

    val c = FocusTheme.colors
    val sp = FocusTheme.spacing
    val screenWidthDp = LocalConfiguration.current.screenWidthDp.dp

    Box(
        modifier = modifier
            .fillMaxSize()
            .focusPageBackground()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = sp.lg, vertical = sp.md),
            verticalArrangement = Arrangement.spacedBy(sp.md),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            DeepFocusTopBar(
                isActive = sessionState.isActive,
                onBack = onBack
            )

            if (sessionState.isActive) {
                ActiveSessionHudCard(
                    sessionState = sessionState,
                    availableApps = availableApps
                )
            } else {
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    val targetByWidth = minOf(screenWidthDp * 0.90f, maxWidth, 420.dp)
                    val maxByHeight = (maxHeight - 64.dp).coerceAtLeast(220.dp)
                    val dialSize = minOf(targetByWidth, maxByHeight)

                    FocusDial(
                        totalMinutes = currentMins,
                        onMinutesChange = { onSelectDuration(it) },
                        presets = listOf(2, 15, 25, 45, 60, 90),
                        dialSize = dialSize,
                        onOpenStepper = { showFineTuneDialog = true }
                    )
                }

                FocusProjectionSummaryPill(
                    currentMins = currentMins,
                    projectedEndTime = projectedEndTime
                )

                SuitcasePreviewRow(
                    packedPackages = sessionState.packedPackages,
                    onOpenPacking = onOpenPacking
                )

                var isStarting by remember { mutableStateOf(false) }
                LaunchedEffect(sessionState.isActive) { isStarting = false }

                HoldToLockButton(
                    text = stringResource(R.string.deep_focus_hold_to_lock, FocusDialGeometry.formatDurationSummary(currentMins)),
                    holdHintText = stringResource(R.string.deep_focus_hold_hint),
                    icon = FgIcons.Lock,
                    enabled = !isStarting,
                    onConfirmed = {
                        if (!isStarting) {
                            isStarting = true
                            permissionState.refresh()
                            if (!permissionState.isAccessibilityEnabled || !permissionState.isOverlayGranted) {
                                isStarting = false
                                showPermissionsDialog = true
                            } else {
                                onStartSession()
                            }
                        }
                    }
                )
            }
        }
    }

    if (showPermissionsDialog) {
        FeaturePermissionsDialog(
            featureName = "Deep Focus Kiosk",
            isAccessibilityGranted = permissionState.isAccessibilityEnabled,
            isOverlayGranted = permissionState.isOverlayGranted,
            onEnableAccessibility = {
                showPermissionsDialog = false
                showDisclosureDialog = true
            },
            onEnableOverlay = {
                showPermissionsDialog = false
                val directIntent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
                if (context.packageManager.resolveActivity(directIntent, PackageManager.MATCH_DEFAULT_ONLY) != null) {
                    context.startActivity(directIntent)
                } else {
                    context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
                }
            },
            onDismiss = { showPermissionsDialog = false }
        )
    }

    if (showDisclosureDialog) {
        AccessibilityDisclosureDialog(
            onAccept = {
                showDisclosureDialog = false
                try {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK })
                } catch (e: Exception) {
                    android.util.Log.d("DeepFocusScreen", "Launch a11y error: ${e.message}")
                }
            },
            onDismiss = { showDisclosureDialog = false }
        )
    }
}

@Composable
private fun DeepFocusTopBar(
    isActive: Boolean,
    onBack: () -> Unit
) {
    val c = FocusTheme.colors
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .size(FocusTheme.sizes.touchTargetMin)
                .clip(CircleShape)
                .background(c.surface2)
        ) {
            Icon(
                painter = painterResource(id = FgIcons.ArrowBack),
                contentDescription = stringResource(R.string.deep_focus_back_cd),
                tint = c.textPrimary
            )
        }
        Spacer(Modifier.width(FocusTheme.spacing.md))
        Column {
            Text(
                text = stringResource(R.string.deep_focus_screen_title),
                color = c.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(if (isActive) R.string.deep_focus_status_active else R.string.deep_focus_status_idle),
                color = if (isActive) c.accent else c.textSecondary,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun FocusProjectionSummaryPill(
    currentMins: Int,
    projectedEndTime: String
) {
    val c = FocusTheme.colors
    Surface(
        shape = RoundedCornerShape(FocusTheme.radii.tile),
        color = c.accentSoft,
        border = androidx.compose.foundation.BorderStroke(FocusTheme.sizes.borderHairline, c.accentBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = FocusTheme.spacing.lg, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.deep_focus_duration_chip, FocusDialGeometry.formatDurationSummary(currentMins)),
                color = c.accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                style = FocusTimeMediumStyle.copy(fontSize = 12.sp)
            )
            Text(
                text = stringResource(R.string.deep_focus_unlocks_at, projectedEndTime),
                color = c.textSecondary,
                fontSize = 12.sp
            )
        }
    }
}
