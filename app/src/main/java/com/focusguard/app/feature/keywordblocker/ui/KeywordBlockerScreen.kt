package com.focusguard.app.feature.keywordblocker.ui
import com.focusguard.app.core.designsystem.icons.FgIcons
import androidx.compose.ui.res.painterResource

import com.focusguard.app.core.designsystem.theme.FocusTheme
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.focusguard.app.core.designsystem.theme.focusPageBackground
import com.focusguard.app.feature.keywordblocker.domain.model.BlockedKeyword
import com.focusguard.app.feature.keywordblocker.ui.components.BlockedWebsiteRow
import com.focusguard.app.feature.keywordblocker.ui.components.KeywordDialogHost
import com.focusguard.app.ui.components.rememberOverlayAndAccessibilityPermissionState
import com.focusguard.app.ui.theme.FocusGuardTheme

/**
 * =====================================================================
 * KeywordBlockerScreen.kt - Main UI Screen (Jetpack Compose)
 * =====================================================================
 *
 * ## 1. Yeh File Kya Karti Hai? (Core Responsibility)
 * Yeh Compose screen user ko unki blocked websites aur keywords ki list dikhati hai,
 * floating action button (+) ke through naya website/keyword block karne deti hai,
 * aur Accessibility Service & System Alert Window (Overlay) permissions check/request karti hai.
 *
 * ## 2. Core UI Components:
 * - `KeywordBlockerTopBar`: Header bar jo total blocked websites ka count live dikhata hai.
 * - `EmptyKeywordState`: Jab koi website blocked nahi hoti, tab user ko motivate karta hai
 *   aur setup guide provide karta hai.
 * - `BlockedKeywordList`: LazyColumn jo blocked websites ko render karta hai with smooth scrolling.
 * - `KeywordDialogHost`: Saare modal dialogs (Add dialog, Permission prompt, Accessibility disclosure,
 *   Challenge typing dialog) ko handle karta hai.
 *
 * ## 3. Permission & Lifecycle Handling (Senior Dev Perspective):
 * - `LifecycleEventObserver` (ON_RESUME): User jab Android Settings me jaakar Accessibility ya Overlay
 *   permission on karke app me wapas aata hai, toh app bina restart kiye permissions ko
 *   instantly auto-refresh kar leti hai (`refreshPermissions()`).
 * - FloatingActionButton click par permission check hota hai—agar permission missing hai toh user
 *   ko feature permission dialog dikhta hai, jisse broken states prevent hoti hain.
 * =====================================================================
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KeywordBlockerScreen(
    uiState: KeywordBlockerUiState,
    onKeywordInputChange: (String) -> Unit,
    onAddKeyword: () -> Unit,
    onRemoveKeyword: (BlockedKeyword) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onChallengeSuccess: (Context) -> Unit = {},
    onCancelChallenge: () -> Unit = {},
    onActivateChallenge: (ChallengeType, String) -> Unit = { _, _ -> },
    onDismissAccountability: () -> Unit = {},
    onClearError: () -> Unit = {}
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var isAddWebsiteDialogOpen by remember { mutableStateOf(false) }
    var showPermissionsDialog by remember { mutableStateOf(false) }
    var showDisclosureDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { error ->
            snackbarHostState.showSnackbar(error)
            onClearError()
        }
    }

    val permissionState = rememberOverlayAndAccessibilityPermissionState(context)
    val isAccessibilityEnabled = permissionState.isAccessibilityEnabled
    val isOverlayGranted = permissionState.isOverlayGranted

    FocusGuardTheme {
        val c = FocusTheme.colors
        Scaffold(
            topBar = { KeywordBlockerTopBar(count = uiState.blockedKeywords.size) },
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = {
                        permissionState.refresh()
                        if (!isAccessibilityEnabled || !isOverlayGranted) {
                            showPermissionsDialog = true
                        } else {
                            isAddWebsiteDialogOpen = true
                        }
                    },
                    containerColor = c.accent,
                    contentColor = c.onAccent,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(painter = painterResource(id = FgIcons.Add), contentDescription = "Block a Website", modifier = Modifier.size(28.dp))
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
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = c.accent)
                            Text("Loading blocked websites...", color = c.textSecondary, fontSize = 13.sp)
                        }
                    }
                } else if (uiState.blockedKeywords.isEmpty()) {
                    EmptyKeywordState(onBlockClick = {
                        permissionState.refresh()
                        if (!isAccessibilityEnabled || !isOverlayGranted) {
                            showPermissionsDialog = true
                        } else {
                            isAddWebsiteDialogOpen = true
                        }
                    })
                } else {
                    BlockedKeywordList(
                        keywords = uiState.blockedKeywords,
                        pendingDeleteKeywordIds = uiState.pendingDeleteKeywordIds,
                        onDelete = onRemoveKeyword
                    )
                }

                KeywordDialogHost(
                    uiState = uiState,
                    isAddDialogOpen = isAddWebsiteDialogOpen,
                    showPermissionsDialog = showPermissionsDialog,
                    showDisclosureDialog = showDisclosureDialog,
                    isAccessibilityEnabled = isAccessibilityEnabled,
                    isOverlayGranted = isOverlayGranted,
                    context = context,
                    onKeywordInputChange = onKeywordInputChange,
                    onAddKeyword = onAddKeyword,
                    onActivateChallenge = onActivateChallenge,
                    onDismissAccountability = onDismissAccountability,
                    onChallengeSuccess = onChallengeSuccess,
                    onCancelChallenge = onCancelChallenge,
                    onCloseAddDialog = { isAddWebsiteDialogOpen = false },
                    onClosePermissions = { showPermissionsDialog = false },
                    onOpenDisclosure = {
                        showPermissionsDialog = false
                        showDisclosureDialog = true
                    },
                    onCloseDisclosure = { showDisclosureDialog = false },
                    onRequirePermissions = {
                        showPermissionsDialog = true
                        isAddWebsiteDialogOpen = false
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KeywordBlockerTopBar(count: Int) {
    val c = FocusTheme.colors
    TopAppBar(
        title = {
            Column {
                Text(text = "Websites & Keywords", color = c.textPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(
                    text = "$count websites blocked",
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
private fun EmptyKeywordState(onBlockClick: () -> Unit) {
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
            Icon(painter = painterResource(id = FgIcons.Language), contentDescription = null, tint = c.accent, modifier = Modifier.size(44.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text("No Websites Blocked Yet", color = c.textPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Tap the + button below to add distracting websites or search keywords (e.g. reddit.com, twitter.com) to lock them across all browsers.",
            color = c.textSecondary,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            lineHeight = 18.sp
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onBlockClick,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
        ) {
            Icon(painter = painterResource(id = FgIcons.Add), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Block", fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
    }
}

@Composable
private fun BlockedKeywordList(
    keywords: List<BlockedKeyword>,
    pendingDeleteKeywordIds: Set<String>,
    onDelete: (BlockedKeyword) -> Unit
) {
    val c = FocusTheme.colors
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = "BLOCKED WEBSITES & KEYWORDS (${keywords.size})",
                color = c.textMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
            )
        }
        items(keywords, key = { "kw_${it.id}_${it.keyword}" }) { item ->
            BlockedWebsiteRow(
                keyword = item,
                isPendingRequest = item.id.toString() in pendingDeleteKeywordIds,
                onDelete = { onDelete(item) }
            )
        }
        item { Spacer(Modifier.height(80.dp)) }
    }
}
