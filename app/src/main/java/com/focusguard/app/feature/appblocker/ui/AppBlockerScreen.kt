package com.focusguard.app.feature.appblocker.ui
import com.focusguard.app.core.designsystem.icons.FgIcons
import androidx.compose.ui.res.painterResource

import com.focusguard.app.core.designsystem.theme.FocusTheme
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.core.model.ChallengeType
import com.focusguard.app.core.model.AppInfo
import com.focusguard.app.core.designsystem.theme.focusPageBackground
import com.focusguard.app.feature.appblocker.ui.components.AppBlockerDialogHost
import com.focusguard.app.feature.appblocker.ui.components.BlockedAppList
import com.focusguard.app.ui.components.AppListSkeleton
import com.focusguard.app.ui.components.rememberOverlayAndAccessibilityPermissionState
import com.focusguard.app.ui.theme.FocusGuardTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppBlockerScreen(
    uiState: AppBlockerUiState,
    onSearchQueryChange: (String) -> Unit,
    onToggleBlock: (AppInfo, Boolean) -> Unit,
    onChallengeSuccess: (Context) -> Unit = {},
    onCancelChallenge: () -> Unit = {},
    onActivateChallenge: (ChallengeType, String) -> Unit = { _, _ -> },
    onDismissAccountability: () -> Unit = {}
) {
    val context = LocalContext.current
    var isAppPickerOpen by remember { mutableStateOf(false) }
    var showPermissionsDialog by remember { mutableStateOf(false) }
    var showDisclosureDialog by remember { mutableStateOf(false) }

    val permissionState = rememberOverlayAndAccessibilityPermissionState(context)
    val isAccessibilityEnabled = permissionState.isAccessibilityEnabled
    val isOverlayGranted = permissionState.isOverlayGranted

    FocusGuardTheme {
        val c = FocusTheme.colors
        Scaffold(
            topBar = { AppBlockerTopBar(count = uiState.blockedApps.size) },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = {
                        permissionState.refresh()
                        if (!isAccessibilityEnabled || !isOverlayGranted) {
                            showPermissionsDialog = true
                        } else {
                            isAppPickerOpen = true
                        }
                    },
                    containerColor = c.accent,
                    contentColor = c.onAccent,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(painter = painterResource(id = FgIcons.Add), contentDescription = "Add Apps to Block", modifier = Modifier.size(28.dp))
                }
            },
            containerColor = c.background
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .focusPageBackground()
            ) {
                if (uiState.isLoading) {
                    AppListSkeleton(count = 7)
                    return@Box
                }

                if (uiState.blockedApps.isEmpty() && uiState.pendingReviewApps.isEmpty() && uiState.unblockedApps.isNotEmpty()) {
                    EmptyAppBlockerState(onSelectAppsClick = {
                        permissionState.refresh()
                        if (!isAccessibilityEnabled || !isOverlayGranted) showPermissionsDialog = true else isAppPickerOpen = true
                    })
                } else {
                    BlockedAppList(
                        uiState = uiState,
                        isAccessibilityEnabled = isAccessibilityEnabled,
                        isOverlayGranted = isOverlayGranted,
                        onOpenPermissions = {
                            permissionState.refresh()
                            showPermissionsDialog = true
                        },
                        onToggleBlock = onToggleBlock
                    )
                }

                AppBlockerDialogHost(
                    uiState = uiState,
                    isAppPickerOpen = isAppPickerOpen,
                    showPermissionsDialog = showPermissionsDialog,
                    showDisclosureDialog = showDisclosureDialog,
                    isAccessibilityEnabled = isAccessibilityEnabled,
                    isOverlayGranted = isOverlayGranted,
                    context = context,
                    onRefreshPermissions = { permissionState.refresh() },
                    onRequestPermissions = { showPermissionsDialog = true },
                    onSearchQueryChange = onSearchQueryChange,
                    onToggleBlock = onToggleBlock,
                    onActivateChallenge = onActivateChallenge,
                    onDismissAccountability = onDismissAccountability,
                    onChallengeSuccess = onChallengeSuccess,
                    onCancelChallenge = onCancelChallenge,
                    onClosePicker = {
                        onSearchQueryChange("")
                        isAppPickerOpen = false
                    },
                    onClosePermissions = { showPermissionsDialog = false },
                    onOpenDisclosure = {
                        showPermissionsDialog = false
                        showDisclosureDialog = true
                    },
                    onCloseDisclosure = { showDisclosureDialog = false }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppBlockerTopBar(count: Int) {
    val c = FocusTheme.colors
    TopAppBar(
        title = {
            Column {
                Text(text = "App Blocker", color = c.textPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(
                    text = "$count apps blocked",
                    color = if (count > 0) c.accent else c.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = c.background)
    )
}

@Composable
private fun EmptyAppBlockerState(onSelectAppsClick: () -> Unit) {
    val c = FocusTheme.colors
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(c.accentSoft)
                .border(1.5.dp, c.accentBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(painter = painterResource(id = FgIcons.Block), contentDescription = null, tint = c.accent, modifier = Modifier.size(44.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text("No Apps Blocked Yet", color = c.textPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Tap the + button below to select distracting apps (like social media, games, or video apps) you want to lock.",
            color = c.textSecondary,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            lineHeight = 18.sp
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onSelectAppsClick,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
            modifier = Modifier.height(48.dp)
        ) {
            Icon(painter = painterResource(id = FgIcons.Add), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Select Apps to Block", fontWeight = FontWeight.Bold)
        }
    }
}
