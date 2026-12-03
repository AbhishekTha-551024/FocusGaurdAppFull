package com.focusguard.app.domain.policy

/**
 * User-visible reason when the auth gate redirects an existing session back to Login.
 */
enum class AuthGateMessage {
    SESSION_REVOKED_OR_DISABLED
}

/**
 * Routing decision for app UI entry (never applied to background protection services, overlays,
 * or Deep Focus kiosk).
 */
sealed interface AuthGateDecision {
    data object Main : AuthGateDecision
    data class Login(val message: AuthGateMessage? = null) : AuthGateDecision
}

data class AuthGateInput(
    val isSignedIn: Boolean,
    val isUserRevokedOrDisabled: Boolean,
    val hasNetwork: Boolean,
    val isOnboardingComplete: Boolean
)

/**
 * Pure Kotlin gate deciding whether the app UI opens into Login or the Main shell.
 *
 * - Revoked/disabled users always return to Login with a message.
 * - Unauthenticated users (including legacy guest users where [AuthGateInput.isOnboardingComplete]
 *   is true) always see Login.
 * - Cached signed-in users enter Main even when [AuthGateInput.hasNetwork] is false.
 */
object AuthGatePolicy {
    fun resolve(input: AuthGateInput): AuthGateDecision = when {
        input.isUserRevokedOrDisabled -> AuthGateDecision.Login(AuthGateMessage.SESSION_REVOKED_OR_DISABLED)
        !input.isSignedIn -> AuthGateDecision.Login(message = null)
        else -> AuthGateDecision.Main
    }
}
