package com.focusguard.app.feature.auth.data

import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption

/** Which Credential Manager option a Google sign-in attempt uses. */
enum class GoogleSignInOptionKind {
    /** `GetGoogleIdOption`: the account bottom sheet. */
    GOOGLE_ID,

    /** `GetSignInWithGoogleOption`: the full "Sign in with Google" flow. */
    SIGN_IN_WITH_GOOGLE
}

private val BOTTOM_SHEET_QUIRK_MANUFACTURERS = setOf("vivo", "iqoo")

/**
 * True for OEM builds (Vivo / iQOO FuntouchOS) whose Credential Manager account bottom sheet returns
 * `GetCredentialCancellationException` as soon as an account is tapped. Those devices go straight to
 * "Sign in with Google".
 */
fun prefersSignInWithGoogle(manufacturer: String?): Boolean =
    manufacturer?.trim()?.lowercase() in BOTTOM_SHEET_QUIRK_MANUFACTURERS

/** Builds the Credential Manager request for [kind] using the OAuth Web client ID [webClientId]. */
fun buildGoogleCredentialRequest(kind: GoogleSignInOptionKind, webClientId: String): GetCredentialRequest {
    val option = when (kind) {
        GoogleSignInOptionKind.GOOGLE_ID -> GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(false)
            .build()
        GoogleSignInOptionKind.SIGN_IN_WITH_GOOGLE -> GetSignInWithGoogleOption.Builder(webClientId).build()
    }
    return GetCredentialRequest.Builder().addCredentialOption(option).build()
}

/**
 * Fetches a Google ID token credential.
 *
 * - When [preferSignInWithGoogle] is true, only [GoogleSignInOptionKind.SIGN_IN_WITH_GOOGLE] is used.
 * - Otherwise [GoogleSignInOptionKind.GOOGLE_ID] is tried first. Any [GetCredentialException] other than a
 *   user cancellation (e.g. `NoCredentialException`) triggers one retry with
 *   [GoogleSignInOptionKind.SIGN_IN_WITH_GOOGLE], Google's recommended fallback.
 *
 * A cancellation from either sheet, and any non-Credential-Manager error, propagates unchanged.
 */
suspend fun <T> fetchGoogleCredentialWithFallback(
    preferSignInWithGoogle: Boolean = false,
    fetch: suspend (GoogleSignInOptionKind) -> T
): T {
    if (preferSignInWithGoogle) return fetch(GoogleSignInOptionKind.SIGN_IN_WITH_GOOGLE)
    return try {
        fetch(GoogleSignInOptionKind.GOOGLE_ID)
    } catch (e: GetCredentialCancellationException) {
        throw e
    } catch (_: GetCredentialException) {
        fetch(GoogleSignInOptionKind.SIGN_IN_WITH_GOOGLE)
    }
}
