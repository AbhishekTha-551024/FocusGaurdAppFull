package com.focusguard.app.feature.auth.data

import androidx.credentials.exceptions.NoCredentialException

/** Which Credential Manager option a Google sign-in attempt uses. */
enum class GoogleSignInOptionKind {
    /** `GetGoogleIdOption`: the account bottom sheet. */
    GOOGLE_ID,

    /** `GetSignInWithGoogleOption`: the full "Sign in with Google" flow. */
    SIGN_IN_WITH_GOOGLE
}

/**
 * Runs [fetch] with [GoogleSignInOptionKind.GOOGLE_ID] first. If Credential Manager reports
 * [NoCredentialException] (common on some OEM builds, e.g. Vivo/Xiaomi, and when no account is listed),
 * retries once with [GoogleSignInOptionKind.SIGN_IN_WITH_GOOGLE], Google's recommended fallback.
 *
 * Any other error, including the user cancelling either sheet, propagates unchanged to the caller.
 */
suspend fun <T> fetchGoogleCredentialWithFallback(fetch: suspend (GoogleSignInOptionKind) -> T): T =
    try {
        fetch(GoogleSignInOptionKind.GOOGLE_ID)
    } catch (_: NoCredentialException) {
        fetch(GoogleSignInOptionKind.SIGN_IN_WITH_GOOGLE)
    }
