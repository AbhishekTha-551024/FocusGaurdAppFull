package com.focusguard.app.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafeNodeUtilsMatcherTest {

    @Test
    fun `app details matcher detects FocusGuard across standard and OEM header resource ids`() {
        val idVariants = listOf(
            "com.android.settings:id/entity_header_title",
            "com.android.settings:id/app_name",
            "com.android.settings:id/app_title",
            ":id/app_name",
            ":id/title"
        )
        for (targetId in idVariants) {
            val detected = SafeNodeUtils.matchesFocusGuardAppDetails(
                findNodesByViewId = { id ->
                    if (id == targetId) listOf("FocusGuard" to null) else emptyList()
                },
                fullScreenText = "app info uninstall force stop"
            )
            assertTrue("Expected detection for viewId=$targetId", detected)
        }
    }

    @Test
    fun `app details matcher detects contentDescription-only header nodes`() {
        val detected = SafeNodeUtils.matchesFocusGuardAppDetails(
            findNodesByViewId = { id ->
                if (id == ":id/entity_header_title") listOf(null to "FocusGuard") else emptyList()
            },
            fullScreenText = ""
        )
        assertTrue(detected)
    }

    @Test
    fun `app details matcher detects FocusGuard from text-only tree without known resource ids`() {
        val noIds: (String) -> List<Pair<String?, String?>> = { emptyList() }

        assertTrue(
            "Text-only tree with English App Info context should match",
            SafeNodeUtils.matchesFocusGuardAppDetails(
                findNodesByViewId = noIds,
                fullScreenText = "App info FocusGuard Uninstall Force stop Storage & cache"
            )
        )

        assertTrue(
            "Text-only tree with package id should match even when app label differs",
            SafeNodeUtils.matchesFocusGuardAppDetails(
                findNodesByViewId = noIds,
                fullScreenText = "Version 1.0.0 com.focusguard.app Permissions Battery"
            )
        )

        assertTrue(
            "Localized Hindi label and App Info keywords should match in text-only tree",
            SafeNodeUtils.matchesFocusGuardAppDetails(
                findNodesByViewId = noIds,
                fullScreenText = "ऐप जानकारी फोकसगार्ड अनइंस्टॉल फ़ोर्स स्टॉप",
                appLabels = listOf("FocusGuard", "फोकसगार्ड")
            )
        )
    }

    @Test
    fun `app details matcher ignores other apps and generic app lists`() {
        val detectedOtherApp = SafeNodeUtils.matchesFocusGuardAppDetails(
            findNodesByViewId = { id ->
                if (id == "com.android.settings:id/entity_header_title") listOf("YouTube" to null) else emptyList()
            },
            fullScreenText = "App info YouTube Uninstall Force stop"
        )
        assertFalse(detectedOtherApp)

        val detectedAllAppsList = SafeNodeUtils.matchesFocusGuardAppDetails(
            findNodesByViewId = { emptyList() },
            fullScreenText = "Downloaded apps Chrome FocusGuard Instagram Settings YouTube"
        )
        assertFalse(
            "All-apps list mentioning FocusGuard without App Info context must not false-trigger",
            detectedAllAppsList
        )
    }

    @Test
    fun `uninstall dialog matcher detects varied resource ids and text-only localized dialogs`() {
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

        assertTrue(
            SafeNodeUtils.matchesUninstallDialog(
                findNodesByViewId = { emptyList() },
                fullScreenText = "क्या आप फोकसगार्ड को अनइंस्टॉल करना चाहते हैं? रद्द करें अनइंस्टॉल"
            )
        )

        assertFalse(
            SafeNodeUtils.matchesUninstallDialog(
                findNodesByViewId = { id ->
                    if (id == ":id/txt_uninstall_main_title") listOf("Instagram" to null) else emptyList()
                },
                fullScreenText = "Do you want to uninstall Instagram? Cancel Uninstall"
            )
        )
    }
}
