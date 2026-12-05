package com.focusguard.app.ui.navigation

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import com.focusguard.app.R
import com.focusguard.app.core.designsystem.motion.FocusMotion
import com.focusguard.app.core.designsystem.motion.rememberReducedMotion
import com.focusguard.app.core.designsystem.theme.FocusTheme
import com.focusguard.app.feature.appblocker.ui.AppBlockerViewModel
import com.focusguard.app.feature.auth.ui.AuthUiState
import com.focusguard.app.feature.auth.ui.AuthViewModel
import com.focusguard.app.feature.home.ui.HomeViewModel
import com.focusguard.app.feature.keywordblocker.ui.KeywordBlockerViewModel
import com.focusguard.app.feature.mindful.ui.MindfulAppsViewModel
import com.focusguard.app.feature.schedules.ui.ScheduleViewModel
import com.focusguard.app.feature.settings.ui.SettingsAppearanceViewModel
import com.focusguard.app.feature.settings.ui.SettingsViewModel
import com.focusguard.app.feature.settings.ui.subpages.SettingsSubPage
import com.focusguard.app.feature.settings.ui.subpages.SettingsSubPageHost
import com.focusguard.app.feature.timelimits.ui.TimeLimitViewModel
import com.focusguard.app.sync.RestoreSummary
import com.focusguard.app.ui.pro.LocalProAccess
import com.focusguard.app.ui.pro.ProAccess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

@Composable
fun MainShellContent(
    context: Context,
    mainPagerState: PagerState,
    coroutineScope: CoroutineScope,
    haptic: HapticFeedback,
    blockSubTab: Int,
    limitsSubTab: Int,
    isSessionActive: Boolean,
    authState: AuthUiState,
    activeSettingsSubPage: SettingsSubPage?,
    onSetActiveSettingsSubPage: (SettingsSubPage?) -> Unit,
    homeViewModel: HomeViewModel,
    appBlockerViewModel: AppBlockerViewModel,
    mindfulAppsViewModel: MindfulAppsViewModel,
    keywordBlockerViewModel: KeywordBlockerViewModel,
    timeLimitViewModel: TimeLimitViewModel,
    scheduleViewModel: ScheduleViewModel,
    settingsViewModel: SettingsViewModel,
    appearanceViewModel: SettingsAppearanceViewModel,
    authViewModel: AuthViewModel,
    restoreSummaryEvents: Flow<RestoreSummary>,
    onNavigateToFocus: () -> Unit,
    onNavigateToOemGuidance: () -> Unit,
    onNavigateToTab: (Int, Int) -> Unit,
    onOpenPaywall: () -> Unit,
    onRequireSignIn: (String, () -> Unit) -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val isPro by appearanceViewModel.isPro.collectAsStateWithLifecycle()
    val storedChallengeType by settingsViewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        appearanceViewModel.refreshEntitlement()
        onPauseOrDispose { }
    }
    val proAccess = ProAccess(isPro = isPro, openUpgrade = onOpenPaywall, currentChallengeType = storedChallengeType.challengeType)
    CompositionLocalProvider(LocalProAccess provides proAccess) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(restoreSummaryEvents) {
        restoreSummaryEvents.collect { summary ->
            snackbarHostState.showSnackbar(
                context.getString(
                    R.string.cloud_restore_summary,
                    summary.restoredAppsCount,
                    summary.restoredKeywordsCount
                )
            )
        }
    }

    AnimatedContent(
        targetState = activeSettingsSubPage,
        transitionSpec = {
            if (reducedMotion) {
                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            } else if (targetState != null) {
                (slideInHorizontally(tween(FocusMotion.MEDIUM_MS)) { it / 4 } + fadeIn(tween(FocusMotion.MEDIUM_MS))) togetherWith
                    (slideOutHorizontally(tween(FocusMotion.MEDIUM_MS)) { -it / 6 } + fadeOut(tween(FocusMotion.FAST_MS)))
            } else {
                (slideInHorizontally(tween(FocusMotion.MEDIUM_MS)) { -it / 6 } + fadeIn(tween(FocusMotion.MEDIUM_MS))) togetherWith
                    (slideOutHorizontally(tween(FocusMotion.MEDIUM_MS)) { it / 4 } + fadeOut(tween(FocusMotion.FAST_MS)))
            }
        },
        label = "settings_subpage_nav"
    ) { subPage ->
        if (subPage != null) {
            SettingsSubPageHost(
                subPage = subPage,
                settingsViewModel = settingsViewModel,
                appearanceViewModel = appearanceViewModel,
                onBack = { onSetActiveSettingsSubPage(null) }
            )
        } else {
            Scaffold(
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    MainBottomBar(
                        currentTab = MainTab.entries[mainPagerState.currentPage],
                        isSessionActive = isSessionActive,
                        onTabSelected = { tab ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            coroutineScope.launch { mainPagerState.scrollToPage(tab.ordinal) }
                        }
                    )
                },
                containerColor = FocusTheme.colors.background
            ) { paddingValues ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                ) {
                    MainContentPager(
                        context = context,
                        pagerState = mainPagerState,
                        blockSubTab = blockSubTab,
                        limitsSubTab = limitsSubTab,
                        authState = authState,
                        homeViewModel = homeViewModel,
                        appBlockerViewModel = appBlockerViewModel,
                        mindfulAppsViewModel = mindfulAppsViewModel,
                        keywordBlockerViewModel = keywordBlockerViewModel,
                        timeLimitViewModel = timeLimitViewModel,
                        scheduleViewModel = scheduleViewModel,
                        settingsViewModel = settingsViewModel,
                        authViewModel = authViewModel,
                        onNavigateToFocus = onNavigateToFocus,
                        onNavigateToOemGuidance = onNavigateToOemGuidance,
                        onNavigateToTab = onNavigateToTab,
                        onNavigateToSettings = {
                            coroutineScope.launch { mainPagerState.scrollToPage(MainTab.SETTINGS.ordinal) }
                        },
                        onOpenSettingsSubPage = { page -> onSetActiveSettingsSubPage(page) },
                        onRequireSignIn = onRequireSignIn
                    )
                }
            }
        }
    }
    }
}
