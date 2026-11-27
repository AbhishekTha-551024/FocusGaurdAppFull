package com.focusguard.app.domain.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchFieldPolicyTest {

    @Test
    fun neverScreensPasswordOtpPinOrSensitiveMessagingAndBankingApps() {
        assertFalse(
            SearchFieldPolicy.isEligibleForSearchScreening(
                packageName = "com.android.chrome",
                isPassword = true,
                viewId = "search_box",
                hintText = "Search",
                className = "android.widget.EditText",
                isSearchEngineOrStoreOrSocial = false
            )
        )
        assertFalse(
            SearchFieldPolicy.isEligibleForSearchScreening(
                packageName = "com.whatsapp",
                isPassword = false,
                viewId = "search_src_text",
                hintText = "Search",
                className = "android.widget.EditText",
                isSearchEngineOrStoreOrSocial = false
            )
        )
        assertFalse(
            SearchFieldPolicy.isEligibleForSearchScreening(
                packageName = "com.phonepe.app",
                isPassword = false,
                viewId = "upi_pin_input",
                hintText = "Enter OTP",
                className = "android.widget.EditText",
                isSearchEngineOrStoreOrSocial = false
            )
        )
        assertFalse(
            SearchFieldPolicy.isEligibleForSearchScreening(
                packageName = "com.google.android.gm",
                isPassword = false,
                viewId = "compose_body",
                hintText = "Compose email",
                className = "android.widget.EditText",
                isSearchEngineOrStoreOrSocial = false
            )
        )
        assertFalse(
            SearchFieldPolicy.isEligibleForSearchScreening(
                packageName = "com.x8bit.bitwarden",
                isPassword = false,
                viewId = "search",
                hintText = "Search vault",
                className = "android.widget.EditText",
                isSearchEngineOrStoreOrSocial = false
            )
        )
    }

    @Test
    fun screensDedicatedSearchBarsOmniboxAndSearchViews() {
        assertTrue(
            SearchFieldPolicy.isEligibleForSearchScreening(
                packageName = "com.android.chrome",
                isPassword = false,
                viewId = "com.android.chrome:id/url_bar",
                hintText = "Search or type web address",
                className = "android.widget.EditText",
                isSearchEngineOrStoreOrSocial = false
            )
        )
        assertTrue(
            SearchFieldPolicy.isEligibleForSearchScreening(
                packageName = "com.android.vending",
                isPassword = false,
                viewId = "com.android.vending:id/search_box_text_input",
                hintText = "Search apps & games",
                className = "android.widget.EditText",
                isSearchEngineOrStoreOrSocial = true
            )
        )
        assertTrue(
            SearchFieldPolicy.isEligibleForSearchScreening(
                packageName = "com.google.android.youtube",
                isPassword = false,
                viewId = null,
                hintText = null,
                className = "androidx.appcompat.widget.SearchView",
                isSearchEngineOrStoreOrSocial = true
            )
        )
    }
}
