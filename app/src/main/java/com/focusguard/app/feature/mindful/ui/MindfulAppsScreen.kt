package com.focusguard.app.feature.mindful.ui
import com.focusguard.app.core.designsystem.icons.FgIcons
import androidx.compose.ui.res.painterResource

import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.domain.policy.MindfulTimingPolicy
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
    onSaveDuration: suspend (MindfulDurationTarget, Int) -> Int? = { _, _ -> R.string.duration_picker_save_error }
) {
    val context = LocalContext.current
    var showPermissionsDialog by remember { mutableStateOf(false) }
    var showDisclosureDialog by remember { mutableStateOf(false) }

    var editingBreath by rememberSaveable { mutableStateOf(false) }
    var editingPackage by rememberSaveable { mutableStateOf<String?>(null) }
    var editingAppName by rememberSaveable { mutableStateOf("") }
    val target = if (editingBreath) MindfulDurationTarget.Breath else
        editingPackage?.let { MindfulDurationTarget.Allowance(it, editingAppName) }
    if (target != null) {
        fun closeEditor() {
            editingBreath = false
            editingPackage = null
        }
        val initialValue = when (target) {
            MindfulDurationTarget.Breath -> uiState.breathSeconds
            is MindfulDurationTarget.Allowance ->
                uiState.allowancesByPackage[target.packageName] ?: MindfulTimingPolicy.DEFAULT_ALLOWANCE_MINUTES
        }
        MindfulDurationEditor(
            target = target,
            initialValue = initialValue,
            onBack = ::closeEditor,
            onSave = { value ->
                onSaveDuration(target, value).also { error ->
                    if (error == null) closeEditor()
                }
            }
        )
        return
    }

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
        MindfulDurationRow(
            title = stringResource(R.string.mindful_breath_duration),
            value = formatMindfulBreathSeconds(uiState.breathSeconds),
            onClick = { editingBreath = true }
        )
        MindfulSearchField(
            query = uiState.searchQuery,
            onQueryChange = onSearchQueryChange
        )
        Spacer(Modifier.height(14.dp))
        if (uiState.isLoading) {
            val c = FocusTheme.colors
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
                    CircularProgressIndicator(color = c.accent)
                    Text("Loading mindful apps...", color = c.textMuted, fontSize = 13.sp)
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
                onEditAllowance = { app ->
                    editingPackage = app.packageName
                    editingAppName = app.appName
                },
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
    onEditAllowance: (AppInfo) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = FocusTheme.colors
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
                    color = c.accent,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
            items(uiState.mindfulApps, key = { "mindful_${it.packageName}" }) { app ->
                MindfulAppCard(
                    app = app,
                    isMindful = true,
                    onToggle = { onToggleMindfulApp(app, false) },
                    allowanceMinutes = uiState.allowancesByPackage[app.packageName],
                    onEditAllowance = { onEditAllowance(app) }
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
