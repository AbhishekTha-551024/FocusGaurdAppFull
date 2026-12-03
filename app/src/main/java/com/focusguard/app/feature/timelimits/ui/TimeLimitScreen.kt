package com.focusguard.app.feature.timelimits.ui
import com.focusguard.app.core.designsystem.icons.FgIcons
import androidx.compose.ui.res.painterResource

import com.focusguard.app.core.designsystem.theme.FocusTheme
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusguard.app.core.model.ChallengeType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.focusguard.app.core.model.AppInfo
import com.focusguard.app.domain.model.FocusFeature
import com.focusguard.app.ui.components.JitPermissionGateSheet
import com.focusguard.app.ui.components.JitPermissionGateViewModel
import com.focusguard.app.feature.timelimits.ui.components.*
import com.focusguard.app.ui.components.rememberOverlayAndAccessibilityPermissionState
import com.focusguard.app.ui.theme.FocusGuardTheme

/**
 * =====================================================================
 * TimeLimitScreen.kt - Main UI Screen (Jetpack Compose)
 * =====================================================================
 *
 * ## 1. Yeh File Kya Karti Hai? (Core Responsibility)
 * Yeh Compose screen user ko unke apps ke active daily time limits (caps), unka aaj ka
 * used screen time, aur progress bar display karti hai. Isme FloatingActionButton (+)
 * se naya time limit set kiya ja sakta hai.
 *
 * ## 2. Core UI Sections:
 * - `TimeLimitTopAppBar`: Header bar with configured limits count counter.
 * - `TimeLimitEmptyState`: Agar koi limit nahi lagi hai toh user ko prompt karta hai.
 * - `ConfiguredTimeLimitsList`: LazyColumn jo active caps ko [CompactTimeLimitRow] ke through render karta hai.
 * - `TimeLimitDialogsHost`: Usage Access explanation, Accessibility Disclosure, Overlay prompt,
 *   aur Typing Challenge dialogs ko host karta hai.
 *
 * ## 3. Lifecycle Observer (Senior Dev Note):
 * - `LifecycleEventObserver` (ON_RESUME) se jab user Android Settings me jaakar "Usage Access"
 *   ya "Accessibility" permission enable karke app me laut-ta hai, toh screen bina restart ke
 *   instant permissions refresh kar leti hai (`refreshPermissions()`).
 * =====================================================================
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeLimitScreen(
    uiState: TimeLimitUiState,
    onSearchQueryChange: (String) -> Unit,
    onToggleLimit: (AppInfo, Int, Boolean) -> Unit,
    onSetTimeLimit: (AppInfo, Int) -> Unit,
    onRequestUsagePermission: () -> Unit,
    onRefreshPermissions: () -> Unit = {},
    onChallengeSuccess: (Context) -> Unit = {},
    onCancelChallenge: () -> Unit = {},
    onActivateChallenge: (ChallengeType, String) -> Unit = { _, _ -> },
    onDismissAccountability: () -> Unit = {}
) {
    val context = LocalContext.current
    var isAddLimitPickerOpen by remember { mutableStateOf(false) }
    var showUsageExplanation by remember { mutableStateOf(false) }
    var showPermissionsDialog by remember { mutableStateOf(false) }
    var showDisclosureDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val jitGateViewModel: JitPermissionGateViewModel = viewModel()
    val jitGateState by jitGateViewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { snackbarHostState.showSnackbar(it) }
    }

    val permissionState = rememberOverlayAndAccessibilityPermissionState(
        context = context,
        onAfterRefresh = onRefreshPermissions
    )
    val isAccessibilityEnabled = permissionState.isAccessibilityEnabled
    val isOverlayGranted = permissionState.isOverlayGranted

    val configuredApps = remember(uiState.apps) {
        uiState.apps.filter { it.isLimitConfigured }
    }

    FocusGuardTheme {
        val c = FocusTheme.colors
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TimeLimitTopAppBar(configuredCount = configuredApps.size)
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = {
                        permissionState.refresh()
                        jitGateViewModel.checkOrPrompt(FocusFeature.TIME_LIMITS, "Daily Time Limits") {
                            isAddLimitPickerOpen = true
                        }
                    },
                    containerColor = c.accent,
                    contentColor = c.onAccent,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(painter = painterResource(id = FgIcons.Add), contentDescription = "Add Time Limit", modifier = Modifier.size(28.dp))
                }
            },
            containerColor = c.background
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .background(Brush.verticalGradient(listOf(c.background, c.surface1, c.background)))
            ) {
                if (uiState.isLoading) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = androidx.compose.ui.Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = c.accent)
                            Text("Loading limits...", color = c.textSecondary, fontSize = 13.sp)
                        }
                    }
                } else if (configuredApps.isEmpty()) {
                    TimeLimitEmptyState(onAddLimitClick = {
                        permissionState.refresh()
                        jitGateViewModel.checkOrPrompt(FocusFeature.TIME_LIMITS, "Daily Time Limits") {
                            isAddLimitPickerOpen = true
                        }
                    })
                } else {
                    ConfiguredTimeLimitsList(
                        configuredApps = configuredApps,
                        pendingLimitPackages = uiState.pendingLimitChangeTypes.keys,
                        onToggleLimit = onToggleLimit
                    )
                }

                TimeLimitDialogsHost(
                    uiState = uiState,
                    context = context,
                    isAddLimitPickerOpen = isAddLimitPickerOpen,
                    showUsageExplanation = showUsageExplanation,
                    showPermissionsDialog = showPermissionsDialog,
                    showDisclosureDialog = showDisclosureDialog,
                    isAccessibilityEnabled = isAccessibilityEnabled,
                    isOverlayGranted = isOverlayGranted,
                    onSearchQueryChange = onSearchQueryChange,
                    onSetTimeLimit = onSetTimeLimit,
                    onRequestUsagePermission = onRequestUsagePermission,
                    onCloseAddPicker = {
                        onSearchQueryChange("")
                        isAddLimitPickerOpen = false
                    },
                    onCloseUsageExplanation = { showUsageExplanation = false },
                    onOpenAddPicker = { isAddLimitPickerOpen = true },
                    onOpenDisclosure = {
                        showPermissionsDialog = false
                        showDisclosureDialog = true
                    },
                    onClosePermissions = { showPermissionsDialog = false },
                    onCloseDisclosure = { showDisclosureDialog = false },
                    onActivateChallenge = onActivateChallenge,
                    onDismissAccountability = onDismissAccountability,
                    onChallengeSuccess = onChallengeSuccess,
                    onCancelChallenge = onCancelChallenge
                )
                JitPermissionGateSheet(
                    uiState = jitGateState,
                    viewModel = jitGateViewModel,
                    onRestoredGrant = { isAddLimitPickerOpen = true }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeLimitTopAppBar(configuredCount: Int) {
    val c = FocusTheme.colors
    TopAppBar(
        title = {
            Column {
                Text(text = "App Time Limits", color = c.textPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(
                    text = if (configuredCount == 0) "No limits active" else "$configuredCount app${if (configuredCount > 1) "s" else ""} limited",
                    color = if (configuredCount > 0) c.accent else c.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = c.background)
    )
}

@Composable
private fun ConfiguredTimeLimitsList(
    configuredApps: List<AppTimeLimitUiModel>,
    pendingLimitPackages: Set<String>,
    onToggleLimit: (AppInfo, Int, Boolean) -> Unit
) {
    val c = FocusTheme.colors
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = "ACTIVE TIME CAPS (${configuredApps.size})",
                color = c.textMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
            )
        }
        items(
            items = configuredApps,
            key = { it.appInfo.packageName },
            contentType = { "time_limit_row" }
        ) { model ->
            CompactTimeLimitRow(
                model = model,
                isPendingRequest = model.appInfo.packageName in pendingLimitPackages,
                onDelete = { onToggleLimit(model.appInfo, model.dailyLimitMinutes, false) }
            )
        }
        item { Spacer(Modifier.height(80.dp)) }
    }
}
