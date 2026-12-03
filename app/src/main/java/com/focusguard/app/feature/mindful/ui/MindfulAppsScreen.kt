package com.focusguard.app.feature.mindful.ui
import com.focusguard.app.core.designsystem.icons.FgIcons
import androidx.compose.ui.res.painterResource

import com.focusguard.app.core.designsystem.theme.FocusTheme
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.res.stringResource
import com.focusguard.app.R
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.core.model.ChallengeType
import com.focusguard.app.core.model.AppInfo
import com.focusguard.app.core.designsystem.theme.focusPageBackground
import com.focusguard.app.feature.mindful.ui.components.*
import com.focusguard.app.ui.components.rememberOverlayAndAccessibilityPermissionState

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
    onDismissAccountability: () -> Unit = {},
    onSaveBreathSeconds: suspend (Int) -> Int? = { _ -> R.string.duration_picker_save_error }
) {
    val context = LocalContext.current
    var showPermissionsDialog by remember { mutableStateOf(false) }
    var showDisclosureDialog by remember { mutableStateOf(false) }

    var editingBreath by rememberSaveable { mutableStateOf(false) }
    val permissionState = rememberOverlayAndAccessibilityPermissionState(context)
    val isAccessibilityEnabled = permissionState.isAccessibilityEnabled
    val isOverlayGranted = permissionState.isOverlayGranted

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
        modifier = Modifier.fillMaxSize().focusPageBackground().imePadding()
            .padding(horizontal = FocusTheme.spacing.lg)
    ) {
        item(key = "breath_duration") {
            Column(verticalArrangement = Arrangement.spacedBy(FocusTheme.spacing.sm)) {
                MindfulDurationRow(
                    title = stringResource(R.string.mindful_breath_duration),
                    value = formatMindfulBreathSeconds(uiState.breathSeconds),
                    expanded = editingBreath,
                    onClick = { editingBreath = !editingBreath }
                )
                if (editingBreath) {
                    MindfulDurationEditor(
                        initialValue = uiState.breathSeconds,
                        onCancel = { editingBreath = false },
                        onSave = { seconds ->
                            onSaveBreathSeconds(seconds).also { error ->
                                if (error == null) editingBreath = false
                            }
                        }
                    )
                }
            }
        }
        item(key = "mindful_search") {
            MindfulSearchField(query = uiState.searchQuery, onQueryChange = onSearchQueryChange)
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
    val c = FocusTheme.colors
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text("Search communication / work apps...", color = c.textMuted, fontSize = 13.sp) },
        leadingIcon = {
            Icon(painter = painterResource(id = FgIcons.Search), contentDescription = null, tint = c.textMuted, modifier = Modifier.size(18.dp))
        },
        trailingIcon = {
            if (query.isNotBlank()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(painter = painterResource(id = FgIcons.Close), contentDescription = "Clear", tint = c.textMuted, modifier = Modifier.size(16.dp))
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = c.accent,
            unfocusedBorderColor = c.borderSubtle,
            focusedTextColor = c.textPrimary,
            unfocusedTextColor = c.textPrimary,
            cursorColor = c.accent
        ),
        singleLine = true
    )
}

@Composable
private fun MindfulAppsList(
    uiState: MindfulAppsUiState,
    onCheckPermissionAndToggle: (AppInfo) -> Unit,
    onToggleMindfulApp: (AppInfo, Boolean) -> Unit,
    modifier: Modifier = Modifier,
    header: LazyListScope.() -> Unit
) {
    val c = FocusTheme.colors
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        header()
        if (uiState.isLoading) {
            item {
                Box(
                    Modifier.fillMaxWidth().padding(vertical = FocusTheme.spacing.xxxl),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = c.accent)
                }
            }
            return@LazyColumn
        }
        if (uiState.mindfulApps.isNotEmpty()) {
            item {
                Text(
                    text = "PAUSED APPS (${uiState.mindfulApps.size})",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.accent,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
            items(uiState.mindfulApps, key = { "mindful_${it.packageName}" }) { app ->
                MindfulAppCard(
                    app = app,
                    isMindful = true,
                    isPendingRequest = app.packageName in uiState.pendingRemovePackages,
                    onToggle = { onToggleMindfulApp(app, false) }
                )
            }
            item {
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = c.divider)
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
                        color = c.textMuted,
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
                    color = c.textMuted,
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
