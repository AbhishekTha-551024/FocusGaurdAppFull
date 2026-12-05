package com.focusguard.app.ui.onboarding

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focusguard.app.R
import com.focusguard.app.blockers.SessionBlockManager
import com.focusguard.app.core.common.constants.Timings
import com.focusguard.app.core.datastore.DesignPreferences
import com.focusguard.app.core.designsystem.components.FocusSplashScreen
import com.focusguard.app.core.designsystem.feedback.FocusFeedbackController
import com.focusguard.app.core.designsystem.feedback.LocalFocusFeedback
import com.focusguard.app.core.designsystem.theme.FocusGuardTheme
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.domain.policy.AuthGateDecision
import com.focusguard.app.domain.policy.AuthGateInput
import com.focusguard.app.domain.policy.AuthGatePolicy
import com.focusguard.app.feature.appblocker.ui.AppBlockerViewModel
import com.focusguard.app.feature.auth.ui.AuthViewModel
import com.focusguard.app.feature.auth.ui.LoginScreen
import com.focusguard.app.feature.auth.ui.launchAddGoogleAccount
import com.focusguard.app.feature.home.ui.HomeViewModel
import com.focusguard.app.feature.keywordblocker.ui.KeywordBlockerViewModel
import com.focusguard.app.feature.mindful.ui.MindfulAppsViewModel
import com.focusguard.app.feature.schedules.ui.ScheduleViewModel
import com.focusguard.app.feature.session.ui.DeepFocusScreen
import com.focusguard.app.feature.session.ui.SessionLockActivity
import com.focusguard.app.feature.session.ui.SessionViewModel
import com.focusguard.app.feature.settings.ui.SettingsAppearanceViewModel
import com.focusguard.app.feature.settings.ui.SettingsViewModel
import com.focusguard.app.feature.settings.ui.subpages.SettingsSubPage
import com.focusguard.app.feature.subscription.ui.ProUpgradeFlow
import com.focusguard.app.feature.subscription.ui.PaywallViewModel
import com.focusguard.app.feature.timelimits.ui.TimeLimitViewModel
import com.focusguard.app.sync.CloudSyncEngine
import com.focusguard.app.sync.CloudSyncStartupGate
import com.focusguard.app.ui.commitment.CommitmentRestoreGate
import com.focusguard.app.ui.navigation.MainShellContent
import com.focusguard.app.ui.navigation.MainTab
import com.focusguard.app.ui.protection.OemGuidanceScreen
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class OnboardingActivity : ComponentActivity() {

    private val onboardingViewModel: OnboardingViewModel by viewModels()
    private val homeViewModel: HomeViewModel by viewModels()
    private val appBlockerViewModel: AppBlockerViewModel by viewModels()
    private val keywordBlockerViewModel: KeywordBlockerViewModel by viewModels()
    private val timeLimitViewModel: TimeLimitViewModel by viewModels()
    private val scheduleViewModel: ScheduleViewModel by viewModels()
    private val settingsViewModel: SettingsViewModel by viewModels()
    private val appearanceViewModel: SettingsAppearanceViewModel by viewModels()
    private val authViewModel: AuthViewModel by viewModels()
    private val mindfulAppsViewModel: MindfulAppsViewModel by viewModels()
    private val sessionViewModel: SessionViewModel by viewModels()
    private val paywallViewModel: PaywallViewModel by viewModels()

    @Inject lateinit var sessionBlockManager: SessionBlockManager
    @Inject lateinit var cloudSyncEngine: CloudSyncEngine
    @Inject lateinit var designPreferences: DesignPreferences
    @Inject lateinit var feedbackController: FocusFeedbackController

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null && !isTaskRoot && intent?.action == Intent.ACTION_MAIN &&
            intent?.hasCategory(Intent.CATEGORY_LAUNCHER) == true
        ) {
            finish()
            return
        }
        feedbackController.warmup()
        setContent {
            val themeMode by designPreferences.themeMode.collectAsStateWithLifecycle(designPreferences.syncThemeMode)
            CompositionLocalProvider(LocalFocusFeedback provides feedbackController) {
                FocusGuardTheme(themeMode = themeMode) {
                    val isDarkTheme = FocusTheme.colors.isDark
                    LaunchedEffect(isDarkTheme) {
                        val barStyle = if (isDarkTheme) {
                            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                        }
                        enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
                    }
                    val mainPagerState = rememberPagerState(initialPage = 0, pageCount = { MainTab.entries.size })
                    val coroutineScope = rememberCoroutineScope()
                    val haptic = LocalHapticFeedback.current
                    var blockSubTab by rememberSaveable { mutableIntStateOf(0) }
                    var limitsSubTab by rememberSaveable { mutableIntStateOf(0) }
                    var activeSettingsSubPage by rememberSaveable { mutableStateOf<SettingsSubPage?>(null) }
                    var isPaywallOpen by rememberSaveable { mutableStateOf(false) }
                    var isOemGuidanceOpen by rememberSaveable { mutableStateOf(false) }
                    var isDeepFocusOpen by rememberSaveable { mutableStateOf(false) }

                    val authState by authViewModel.uiState.collectAsStateWithLifecycle()
                    val cloudSyncStatus by cloudSyncEngine.syncStatus.collectAsStateWithLifecycle()
                    val settingsUiState by settingsViewModel.uiState.collectAsStateWithLifecycle()
                    val sessionState by sessionViewModel.uiState.collectAsStateWithLifecycle()
                    val isOnboardingComplete by onboardingViewModel.isOnboardingComplete.collectAsStateWithLifecycle()
                    val restoreStatus by onboardingViewModel.commitmentRestoreStatus.collectAsStateWithLifecycle()

                    val addGoogleAccountLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.StartActivityForResult()
                    ) {
                        authViewModel.clearError()
                    }

                    LaunchedEffect(authState.user) {
                        if (authState.user != null) {
                            onboardingViewModel.completeOnboarding()
                        }
                    }

                    var isRestoreGateTimedOut by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) {
                        delay(Timings.COMMITMENT_GATE_HARD_TIMEOUT_MS)
                        isRestoreGateTimedOut = true
                    }
                    val isRestoreGating = restoreStatus.isGating && !isRestoreGateTimedOut
                    BackHandler(enabled = isRestoreGating) { }

                    var isSyncGateTimedOut by remember { mutableStateOf(false) }
                    LaunchedEffect(authState.isAuthResolved, authState.user?.id, settingsUiState.isInitialSettingsSnapshotLoaded) {
                        isSyncGateTimedOut = false
                        if (authState.isAuthResolved && authState.user != null && settingsUiState.isInitialSettingsSnapshotLoaded) {
                            delay(CloudSyncStartupGate.DEFAULT_SYNC_TIMEOUT_MS)
                            isSyncGateTimedOut = true
                        }
                    }

                    val authDecision = AuthGatePolicy.resolve(
                        AuthGateInput(
                            isSignedIn = authState.user != null,
                            isUserRevokedOrDisabled = authState.gateMessage != null,
                            hasNetwork = true,
                            isOnboardingComplete = isOnboardingComplete
                        )
                    )

                    LaunchedEffect(authDecision) {
                        if (authDecision is AuthGateDecision.Login) {
                            activeSettingsSubPage = null
                            isPaywallOpen = false
                            isDeepFocusOpen = false
                            isOemGuidanceOpen = false
                            if (mainPagerState.currentPage != 0) {
                                mainPagerState.scrollToPage(0)
                            }
                        }
                    }

                    BackHandler(
                        enabled = !isRestoreGating &&
                            authState.isAuthResolved &&
                            authDecision is AuthGateDecision.Main &&
                            (isPaywallOpen || activeSettingsSubPage != null || isDeepFocusOpen || isOemGuidanceOpen || mainPagerState.currentPage != 0)
                    ) {
                        when {
                            isPaywallOpen -> isPaywallOpen = false
                            activeSettingsSubPage != null -> activeSettingsSubPage = null
                            isDeepFocusOpen -> isDeepFocusOpen = false
                            isOemGuidanceOpen -> isOemGuidanceOpen = false
                            mainPagerState.currentPage != 0 -> coroutineScope.launch { mainPagerState.scrollToPage(0) }
                        }
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                    if (isRestoreGating) {
                        CommitmentRestoreGate(status = restoreStatus)
                    } else if (!authState.isAuthResolved) {
                        FocusSplashScreen()
                    } else if (authDecision is AuthGateDecision.Login) {
                        LoginScreen(
                            authState = authState,
                            onSignInWithGoogle = {
                                authViewModel.signInWithGoogle(this@OnboardingActivity)
                            },
                            onAddGoogleAccount = {
                                val launched = launchAddGoogleAccount(this@OnboardingActivity) { intent ->
                                    addGoogleAccountLauncher.launch(intent)
                                }
                                if (!launched) {
                                    Toast.makeText(
                                        this@OnboardingActivity,
                                        R.string.auth_add_account_unavailable,
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        )
                    } else if (isOemGuidanceOpen) {
                        OemGuidanceScreen(
                            onBack = {
                                isOemGuidanceOpen = false
                                homeViewModel.acknowledgeOemGuidance()
                            }
                        )
                    } else if (isDeepFocusOpen) {
                        LaunchedEffect(sessionState.isActive) {
                            if (sessionState.isActive) {
                                isDeepFocusOpen = false
                                SessionLockActivity.start(this@OnboardingActivity)
                            }
                        }
                        DeepFocusScreen(
                            sessionState = sessionState,
                            availableApps = sessionState.availableApps,
                            onSelectDuration = { mins -> sessionViewModel.setDuration(mins) },
                            onOpenPacking = { sessionViewModel.openPackingDialog() },
                            onClosePacking = { sessionViewModel.closePackingDialog() },
                            onStartSession = { sessionViewModel.startSession() },
                            onTogglePackageInSuitcase = { pkg -> sessionViewModel.togglePackageInSuitcase(pkg) },
                            onQuickPackUtilities = { apps -> sessionViewModel.quickPackUtilities(apps) },
                            onApplyPreset = { preset -> sessionViewModel.applyPreset(preset) },
                            onSearchSuitcaseQueryChange = { q -> sessionViewModel.setSearchQuery(q) },
                            onBack = { isDeepFocusOpen = false }
                        )
                    } else if (CloudSyncStartupGate.shouldWaitForSettings(
                            isAuthResolved = authState.isAuthResolved,
                            isSignedIn = authState.user != null,
                            isLocalSettingsReady = settingsUiState.isInitialSettingsSnapshotLoaded,
                            syncStatus = cloudSyncStatus,
                            isTimedOut = isSyncGateTimedOut
                        )
                    ) {
                        FocusSplashScreen()
                    } else {
                        MainShellContent(
                            context = this@OnboardingActivity,
                            mainPagerState = mainPagerState,
                            coroutineScope = coroutineScope,
                            haptic = haptic,
                            blockSubTab = blockSubTab,
                            limitsSubTab = limitsSubTab,
                            isSessionActive = sessionState.isActive,
                            authState = authState,
                            activeSettingsSubPage = activeSettingsSubPage,
                            onSetActiveSettingsSubPage = { activeSettingsSubPage = it },
                            homeViewModel = homeViewModel,
                            appBlockerViewModel = appBlockerViewModel,
                            mindfulAppsViewModel = mindfulAppsViewModel,
                            keywordBlockerViewModel = keywordBlockerViewModel,
                            timeLimitViewModel = timeLimitViewModel,
                            scheduleViewModel = scheduleViewModel,
                            settingsViewModel = settingsViewModel,
                            appearanceViewModel = appearanceViewModel,
                            authViewModel = authViewModel,
                            restoreSummaryEvents = cloudSyncEngine.restoreSummaryEvents,
                            onNavigateToFocus = { isDeepFocusOpen = true },
                            onNavigateToOemGuidance = { isOemGuidanceOpen = true },
                            onNavigateToTab = { tabIdx, subTabIdx ->
                                val targetTab = if (tabIdx == 1) MainTab.BLOCK else MainTab.LIMITS
                                if (tabIdx == 1) blockSubTab = subTabIdx else if (tabIdx == 2) limitsSubTab = subTabIdx
                                if (tabIdx == 1 || tabIdx == 2) coroutineScope.launch { mainPagerState.scrollToPage(targetTab.ordinal) }
                            },
                            onOpenPaywall = { isPaywallOpen = true },
                            onRequireSignIn = { _, action -> if (authState.user != null) action() }
                        )
                    }
                    AnimatedVisibility(visible = isPaywallOpen, enter = fadeIn(), exit = fadeOut()) {
                        ProUpgradeFlow(viewModel = paywallViewModel, onClose = { isPaywallOpen = false })
                    }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::sessionBlockManager.isInitialized && sessionBlockManager.isSessionCurrentlyActive()) {
            SessionLockActivity.start(this)
            return
        }
        onboardingViewModel.refresh()
        homeViewModel.refreshPermissions()
    }
}
