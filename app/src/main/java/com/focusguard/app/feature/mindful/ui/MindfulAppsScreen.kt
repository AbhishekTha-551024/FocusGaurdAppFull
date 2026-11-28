package com.focusguard.app.feature.mindful.ui

import com.focusguard.app.core.designsystem.theme.FocusObsidianColors

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.core.model.ChallengeType
import com.focusguard.app.core.model.AppInfo
import com.focusguard.app.core.designsystem.theme.focusPageBackground
import com.focusguard.app.feature.mindful.ui.components.*
import com.focusguard.app.ui.components.rememberOverlayAndAccessibilityPermissionState

private val Emerald500 = FocusObsidianColors.accent
private val Emerald400 = FocusObsidianColors.accent
private val TextMuted = FocusObsidianColors.textMuted

@Composable
fun MindfulAppsScreen(
    uiState: MindfulAppsUiState,
    onSearchQueryChange: (String) -> Unit,
    onToggleMindfulApp: (AppInfo, Boolean) -> Unit,
    onConfirmAddMindfulApp: (AppInfo) -> Unit = {},
    onDismissConfirmAddMindfulApp: () -> Unit = {},
    onChallengeSuccess: (Context) -> Unit = {},
    onCancelChallenge: () -> Unit = {},
    onActivateChallenge: (ChallengeType, String) -> Unit = { _, _ -> },
    onDismissAccountability: () -> Unit = {}
) {
    val context = LocalContext.current
    var showPermissionsDialog by remember { mutableStateOf(false) }
    var showDisclosureDialog by remember { mutableStateOf(false) }

    val permissionState = rememberOverlayAndAccessibilityPermissionState(context)
    val isAccessibilityEnabled = permissionState.isAccessibilityEnabled
    val isOverlayGranted = permissionState.isOverlayGranted

    Column(
        modifier = Modifier
            .fillMaxSize()
            .focusPageBackground()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        MindfulSearchField(
            query = uiState.searchQuery,
            onQueryChange = onSearchQueryChange
        )
        Spacer(Modifier.height(14.dp))
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 48.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = Emerald400)
                    Text("Loading mindful apps...", color = TextMuted, fontSize = 13.sp)
                }
            }
        } else {
            MindfulAppsList(
                uiState = uiState,
                onCheckPermissionAndToggle = { app ->
                    permissionState.refresh()
                    if (!isAccessibilityEnabled || !isOverlayGranted) {
                        showPermissionsDialog = true
                    } else {
                        onToggleMindfulApp(app, true)
                    }
                },
                onToggleMindfulApp = onToggleMindfulApp,
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    MindfulDialogsHost(
        uiState = uiState,
        context = context,
        showPermissionsDialog = showPermissionsDialog,
        showDisclosureDialog = showDisclosureDialog,
        isAccessibilityEnabled = isAccessibilityEnabled,
        isOverlayGranted = isOverlayGranted,
        onRefreshPermissions = { permissionState.refresh() },
        onOpenPermissions = { showPermissionsDialog = true },
        onClosePermissions = { showPermissionsDialog = false },
        onOpenDisclosure = { showDisclosureDialog = true },
        onCloseDisclosure = { showDisclosureDialog = false },
        onConfirmAddMindfulApp = onConfirmAddMindfulApp,
        onDismissConfirmAddMindfulApp = onDismissConfirmAddMindfulApp,
        onActivateChallenge = onActivateChallenge,
        onDismissAccountability = onDismissAccountability,
        onChallengeSuccess = onChallengeSuccess,
        onCancelChallenge = onCancelChallenge
    )
}

@Composable
private fun MindfulSearchField(
    query: String,
    onQueryChange: (String) -> Unit
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text("Search communication / work apps...", color = Color(0x55FFFFFF), fontSize = 13.sp) },
        leadingIcon = {
            Icon(Icons.Default.Search, contentDescription = null, tint = Color(0x88FFFFFF), modifier = Modifier.size(18.dp))
        },
        trailingIcon = {
            if (query.isNotBlank()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = "Clear", tint = Color(0x88FFFFFF), modifier = Modifier.size(16.dp))
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Emerald500,
            unfocusedBorderColor = Color(0x22FFFFFF),
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            cursorColor = Emerald400
        ),
        singleLine = true
    )
}

@Composable
private fun MindfulAppsList(
    uiState: MindfulAppsUiState,
    onCheckPermissionAndToggle: (AppInfo) -> Unit,
    onToggleMindfulApp: (AppInfo, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (uiState.mindfulApps.isNotEmpty()) {
            item {
                Text(
                    text = "PAUSED APPS (${uiState.mindfulApps.size})",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Emerald400,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
            items(uiState.mindfulApps, key = { "mindful_${it.packageName}" }) { app ->
                MindfulAppCard(
                    app = app,
                    isMindful = true,
                    onToggle = { onToggleMindfulApp(app, false) }
                )
            }
            item {
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = Color(0x1AFFFFFF))
                Spacer(Modifier.height(8.dp))
            }
        }
        if (uiState.mindfulApps.isEmpty() && uiState.availableApps.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (uiState.searchQuery.isNotBlank()) "No apps found matching \"${uiState.searchQuery}\"" else "No apps available",
                        color = TextMuted,
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            item {
                Text(
                    text = "ADD TO MINDFUL PAUSE (${uiState.availableApps.size})",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextMuted,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
            items(uiState.availableApps, key = { "avail_${it.packageName}" }) { app ->
                MindfulAppCard(
                    app = app,
                    isMindful = false,
                    onToggle = { onCheckPermissionAndToggle(app) }
                )
            }
        }
        item { Spacer(Modifier.height(30.dp)) }
    }
}
