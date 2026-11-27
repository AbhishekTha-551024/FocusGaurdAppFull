package com.focusguard.app.domain.model

/**
 * Pure Kotlin privacy & non-search field filter for Layer 3 search-query screening.
 *
 * Ensures FocusGuard NEVER inspects password/PIN/OTP fields or non-search personal form
 * inputs (e.g., banking amount, personal notes body, email body). Zero `android.*` imports.
 */
object SearchFieldPolicy {

    private val EXCLUDED_SENSITIVE_PACKAGES = setOf(
        "com.whatsapp",
        "com.whatsapp.w4b",
        "org.telegram.messenger",
        "org.thoughtcrime.securesms",
        "com.google.android.apps.messaging",
        "com.android.messaging",
        "com.samsung.android.messaging",
        "com.google.android.gm",
        "com.microsoft.office.outlook",
        "com.phonepe.app",
        "com.google.android.apps.nbu.paisa.user",
        "net.one97.paytm",
        "in.org.npci.upiapp",
        "com.csam.icici.bank.imobile",
        "com.sbi.lotusintouch",
        "com.snapwork.hdfc",
        "com.msf.kbank.mobile",
        "com.google.android.apps.walletnfcrel",
        "com.lastpass.lpandroid",
        "com.x8bit.bitwarden",
        "keepass2android.keepass2android"
    )

    private val SEARCH_VIEW_ID_HINTS = listOf(
        "search", "query", "omnibox", "url", "address", "location",
        "find", "lookup", "filter", "voice_search", "transcription"
    )

    private val NON_SEARCH_VIEW_ID_HINTS = listOf(
        "password", "passcode", "pin", "otp", "cvv", "card_number",
        "compose_body", "message_edit", "chat_input", "comment_edit", "note_body"
    )

    fun isEligibleForSearchScreening(
        packageName: String,
        isPassword: Boolean,
        viewId: String?,
        hintText: String?,
        className: String?,
        isSearchEngineOrStoreOrSocial: Boolean
    ): Boolean {
        if (isPassword) return false
        val lowerPkg = packageName.lowercase()
        if (lowerPkg in EXCLUDED_SENSITIVE_PACKAGES) return false

        val lowerId = viewId?.lowercase().orEmpty()
        if (NON_SEARCH_VIEW_ID_HINTS.any { lowerId.contains(it) }) return false

        val lowerHint = hintText?.lowercase().orEmpty()
        if (lowerHint.contains("password") || lowerHint.contains("pin") || lowerHint.contains("otp")) {
            return false
        }

        if (SEARCH_VIEW_ID_HINTS.any { lowerId.contains(it) }) return true
        if (className?.contains("SearchView", ignoreCase = true) == true) return true
        if (lowerHint.contains("search")) return true

        // Only inspect unlabelled editable controls in dedicated search/video/store/social hubs
        return isSearchEngineOrStoreOrSocial && lowerId.isEmpty() && lowerHint.isEmpty()
    }
}
