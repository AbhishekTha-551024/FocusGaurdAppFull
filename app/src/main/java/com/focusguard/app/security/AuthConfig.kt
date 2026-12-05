package com.focusguard.app.security

/**
 * Configuration for Google Sign-In & Authentication in FocusGuard.
 *
 * To connect to your Google Cloud / Firebase project:
 * 1. Open Google Cloud Console or Firebase Console.
 * 2. Register every signing SHA-1 for the app's applicationId (debug, upload, and each Play app signing
 *    key, including previous keys) in Firebase, then re-download `google-services.json`.
 * 3. Create a Web OAuth 2.0 Client ID.
 * 4. Paste your Web Client ID into [GOOGLE_WEB_CLIENT_ID] below.
 */
object AuthConfig {
    /**
     * Your OAuth 2.0 Web Client ID from Google Cloud / Firebase Console.
     */
    const val GOOGLE_WEB_CLIENT_ID: String = "1095762404441-euk72d1aso27kdf8bcuclu8j316bo99c.apps.googleusercontent.com"

    val isConfigured: Boolean
        get() = GOOGLE_WEB_CLIENT_ID.isNotBlank() && !GOOGLE_WEB_CLIENT_ID.startsWith("YOUR_")
}
