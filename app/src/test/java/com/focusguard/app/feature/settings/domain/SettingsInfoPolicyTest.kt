package com.focusguard.app.feature.settings.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsInfoPolicyTest {

    @Test
    fun `NoticeUnreadPolicy shows unread until latest version is read`() {
        val latest = NoticeUnreadPolicy.latestVersion
        assertTrue(latest.isNotBlank())
        assertTrue(NoticeUnreadPolicy.hasUnread("", latest))
        assertTrue(NoticeUnreadPolicy.hasUnread("1.6.0", latest))
        assertFalse(NoticeUnreadPolicy.hasUnread(latest, latest))
        assertFalse(NoticeUnreadPolicy.hasUnread("  $latest  ", latest))
    }

    @Test
    fun `FaqSearchPolicy filters multi-word queries and categories case-insensitively`() {
        val sample = listOf(
            FaqEntry("1", "permissions", "Why Accessibility is needed?", "Inspects foreground app locally."),
            FaqEntry("2", "deep_focus", "Can I allow calls in Deep Focus?", "Dialer and emergency apps stay reachable."),
            FaqEntry("3", "privacy", "Does FocusGuard upload my searches?", "All text matching stays on-device.")
        )

        assertEquals(3, FaqSearchPolicy.filter(sample, "", FaqSearchPolicy.CATEGORY_ALL).size)
        assertEquals(listOf("2"), FaqSearchPolicy.filter(sample, "calls focus").map { it.id })
        assertEquals(listOf("3"), FaqSearchPolicy.filter(sample, "ON-DEVICE").map { it.id })
        assertEquals(listOf("1"), FaqSearchPolicy.filter(sample, "", "permissions").map { it.id })
        assertTrue(FaqSearchPolicy.filter(sample, "unrelated_token", "permissions").isEmpty())
    }

    @Test
    fun `FeedbackDraftPolicy includes ONLY app version, android version, and device model when opted in`() {
        val withoutInfo = FeedbackDraftPolicy.buildBody(
            userMessage = "Dial feels smooth",
            includeDeviceInfo = false,
            appVersion = "1.6.0 (16)",
            androidVersion = "15 (API 35)",
            deviceModel = "vivo V2355"
        )
        assertFalse(withoutInfo.contains("Device info"))
        assertFalse(withoutInfo.contains("vivo V2355"))

        val withInfo = FeedbackDraftPolicy.buildBody(
            userMessage = "Dial feels smooth",
            includeDeviceInfo = true,
            appVersion = "1.6.0 (16)",
            androidVersion = "15 (API 35)",
            deviceModel = "vivo V2355"
        )
        assertTrue(withInfo.contains("App version: 1.6.0 (16)"))
        assertTrue(withInfo.contains("Android version: 15 (API 35)"))
        assertTrue(withInfo.contains("Device model: vivo V2355"))
        // Must not embed extra hardware/network/user identifiers
        assertFalse(withInfo.contains("IMEI", ignoreCase = true))
        assertFalse(withInfo.contains("Serial", ignoreCase = true))
    }
}
