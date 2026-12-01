package com.focusguard.app.service.handlers

import com.focusguard.app.domain.model.SearchFieldPolicy
import com.focusguard.app.domain.policy.UninstallAttemptDecision
import com.focusguard.app.domain.policy.UninstallAttemptPolicy
import com.focusguard.app.service.utils.PackageClassifier
import com.focusguard.app.utils.SafeNodeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression fixture ensuring Google Play Store searches, app pages, and Manage apps
 * are never routed to the uninstall-dialog blocker, while system package-installer
 * uninstall dialogs and Play Store search-field screening remain intact.
 */
class PlayStoreSearchRegressionTest {

    @Test
    fun playStoreSearchQueriesAreNeverClassifiedAsInstallerOrBlockedByUninstallPolicy() {
        val playStorePackage = "com.android.vending"
        val playStoreClasses = listOf(
            "com.google.android.finsky.activities.MainActivity",
            "com.android.vending.AssetBrowserActivity",
            "com.google.android.finsky.search.SearchActivity"
        )
        val queries = listOf("focus", "guard", "uninstall", "focus guard")

        playStoreClasses.forEach { cls ->
            assertFalse(
                "Play Store ($cls) must not route to PackageInstallerHandler",
                PackageClassifier.isInstallerPackage(playStorePackage, cls)
            )
            assertFalse(PackageClassifier.isSettingsPackage(playStorePackage))
        }

        queries.forEach { query ->
            val isInstallerScreen = PackageClassifier.isInstallerPackage(
                playStorePackage,
                "com.google.android.finsky.activities.MainActivity"
            )
            val decision = UninstallAttemptPolicy.evaluate(
                isUninstallProtectionEnabled = true,
                isDeviceAdminActive = true,
                isTimedLockExpired = false,
                isLauncherPopupForFocusGuard = false,
                isLauncherHideAppsForFocusGuard = false,
                isAppInfoOrUninstallScreen = isInstallerScreen
            )
            assertEquals(
                "Play Store search '$query' must produce Allow",
                UninstallAttemptDecision.Allow,
                decision
            )
            assertTrue(
                "Search screening remains eligible for Play Store query '$query'",
                SearchFieldPolicy.isEligibleForSearchScreening(
                    packageName = playStorePackage,
                    isPassword = false,
                    viewId = "com.android.vending:id/search_box_text_input",
                    hintText = "Search apps & games",
                    className = "android.widget.EditText",
                    isSearchEngineOrStoreOrSocial = true
                )
            )
            assertFalse(
                "Play Store search UI for '$query' must not match uninstall confirmation dialog",
                SafeNodeUtils.matchesUninstallDialog(
                    findNodesByViewId = { emptyList() },
                    fullScreenText = "Search apps & games $query"
                )
            )
        }
    }

    @Test
    fun systemPackageInstallerUninstallDialogStillRoutesAndBlocks() {
        assertTrue(
            PackageClassifier.isInstallerPackage(
                "com.google.android.packageinstaller",
                "com.android.packageinstaller.UninstallerActivity"
            )
        )
        assertTrue(
            SafeNodeUtils.matchesUninstallDialog(
                findNodesByViewId = { id ->
                    if (id == "com.google.android.packageinstaller:id/app_name") {
                        listOf("FocusGuard" to null)
                    } else {
                        emptyList()
                    }
                },
                fullScreenText = "Do you want to uninstall this app? Cancel Uninstall"
            )
        )
    }
}
