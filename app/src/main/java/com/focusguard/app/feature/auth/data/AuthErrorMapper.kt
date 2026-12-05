package com.focusguard.app.feature.auth.data

import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.focusguard.app.core.common.result.AppError
import com.focusguard.app.feature.auth.domain.repository.AuthErrorCodes
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import java.io.IOException

/**
 * Maps Credential Manager and Firebase Auth exceptions to typed [AppError] values without exposing
 * raw emails, tokens, or internal identifiers.
 */
object AuthErrorMapper {

    private const val MAX_CAUSE_DEPTH = 4
    private val playServicesConfigCodeRegex = Regex("""(?:^|[\s\[])10(?::(?!\d)|\])""")
    private val playServicesReauthCodeRegex = Regex("""(?:^|[\s\[])16(?::(?!\d)|\])""")
    private val playServicesNetworkCodeRegex = Regex("""(?:^|[\s\[])7(?::(?!\d)|\])""")

    private val revokedFirebaseErrorCodes = setOf(
        "ERROR_USER_DISABLED",
        "ERROR_USER_NOT_FOUND",
        "ERROR_USER_TOKEN_EXPIRED",
        "ERROR_INVALID_USER_TOKEN"
    )

    fun mapSignInError(throwable: Throwable): AppError = mapInternal(throwable, depth = 0)

    fun isRevokedOrDisabled(throwable: Throwable, depth: Int = 0): Boolean {
        if (depth > MAX_CAUSE_DEPTH) return false
        if (throwable is FirebaseAuthInvalidUserException) return true
        if (throwable is FirebaseAuthException && throwable.errorCode in revokedFirebaseErrorCodes) {
            return true
        }
        val cause = throwable.cause
        return cause != null && cause !== throwable && isRevokedOrDisabled(cause, depth + 1)
    }

    private fun mapInternal(throwable: Throwable, depth: Int): AppError {
        if (depth > MAX_CAUSE_DEPTH) {
            return AppError.UnknownError(
                errorCode = AuthErrorCodes.UNKNOWN,
                errorMessage = "Authentication failed",
                throwable = throwable
            )
        }

        when (throwable) {
            is GetCredentialCancellationException -> {
                if (isMaskedConfigError(throwable.message)) {
                    return AppError.AuthError(
                        errorCode = AuthErrorCodes.CONFIG_ERROR,
                        errorMessage = "Google Sign-In configuration error",
                        throwable = throwable
                    )
                }
                return AppError.AuthError(
                    errorCode = AuthErrorCodes.CANCELLED,
                    errorMessage = "Google sign-in was cancelled",
                    throwable = throwable
                )
            }
            is NoCredentialException -> {
                return AppError.AuthError(
                    errorCode = AuthErrorCodes.NO_ACCOUNT,
                    errorMessage = "No Google account found on this device",
                    throwable = throwable
                )
            }
            is FirebaseNetworkException,
            is IOException,
            is GetCredentialInterruptedException -> {
                return AppError.NetworkError(
                    errorCode = AuthErrorCodes.NETWORK,
                    errorMessage = "Network connection unavailable",
                    throwable = throwable
                )
            }
            is FirebaseAuthInvalidUserException -> {
                return AppError.AuthError(
                    errorCode = AuthErrorCodes.REVOKED_OR_DISABLED,
                    errorMessage = "Account disabled or no longer active",
                    throwable = throwable
                )
            }
            is FirebaseAuthInvalidCredentialsException,
            is GoogleIdTokenParsingException -> {
                return AppError.AuthError(
                    errorCode = AuthErrorCodes.INVALID_CREDENTIAL,
                    errorMessage = "Invalid or expired Google credential",
                    throwable = throwable
                )
            }
            is GetCredentialProviderConfigurationException,
            is GetCredentialUnsupportedException -> {
                return AppError.AuthError(
                    errorCode = AuthErrorCodes.CONFIG_ERROR,
                    errorMessage = "Google Sign-In is not configured on this device",
                    throwable = throwable
                )
            }
            is FirebaseAuthException -> {
                return mapFirebaseAuthException(throwable)
            }
        }

        val message = throwable.message?.lowercase().orEmpty()
        when {
            message.contains("developer_error") ||
                playServicesConfigCodeRegex.containsMatchIn(message) -> {
                return AppError.AuthError(
                    errorCode = AuthErrorCodes.CONFIG_ERROR,
                    errorMessage = "Google Sign-In configuration error",
                    throwable = throwable
                )
            }
            message.contains("28441") || message.contains("no credentials") -> {
                return AppError.AuthError(
                    errorCode = AuthErrorCodes.NO_ACCOUNT,
                    errorMessage = "No Google account found on this device",
                    throwable = throwable
                )
            }
            isNetworkMessage(message) -> {
                return AppError.NetworkError(
                    errorCode = AuthErrorCodes.NETWORK,
                    errorMessage = "Network connection unavailable",
                    throwable = throwable
                )
            }
        }

        val cause = throwable.cause
        if (cause != null && cause !== throwable) {
            val mappedCause = mapInternal(cause, depth + 1)
            if (mappedCause !is AppError.UnknownError) return mappedCause
        }

        return AppError.UnknownError(
            errorCode = AuthErrorCodes.UNKNOWN,
            errorMessage = "Authentication failed",
            throwable = throwable
        )
    }

    private fun mapFirebaseAuthException(exception: FirebaseAuthException): AppError {
        val code = exception.errorCode
        return when {
            code in revokedFirebaseErrorCodes -> AppError.AuthError(
                errorCode = AuthErrorCodes.REVOKED_OR_DISABLED,
                errorMessage = "Account disabled or no longer active",
                throwable = exception
            )
            code == "ERROR_NETWORK_REQUEST_FAILED" -> AppError.NetworkError(
                errorCode = AuthErrorCodes.NETWORK,
                errorMessage = "Network connection unavailable",
                throwable = exception
            )
            code == "ERROR_OPERATION_NOT_ALLOWED" -> AppError.AuthError(
                errorCode = AuthErrorCodes.CONFIG_ERROR,
                errorMessage = "Google Sign-In is disabled in project settings",
                throwable = exception
            )
            else -> AppError.AuthError(
                errorCode = AuthErrorCodes.INVALID_CREDENTIAL,
                errorMessage = "Invalid or expired Google credential",
                throwable = exception
            )
        }
    }

    /**
     * Play services reports an unregistered package/SHA-1 or a foreign Web client ID as a
     * "cancellation" (`[16] Account reauth failed`, or `[10]` developer error). Those are not user cancels.
     */
    private fun isMaskedConfigError(message: String?): Boolean {
        val lower = message?.lowercase() ?: return false
        return lower.contains("reauth") ||
            lower.contains("developer_error") ||
            playServicesReauthCodeRegex.containsMatchIn(lower) ||
            playServicesConfigCodeRegex.containsMatchIn(lower)
    }

    private fun isNetworkMessage(lowerMessage: String): Boolean =
        lowerMessage.contains("network") ||
            lowerMessage.contains("unable to resolve host") ||
            lowerMessage.contains("timed out") ||
            lowerMessage.contains("timeout") ||
            lowerMessage.contains("connection") ||
            lowerMessage.contains("offline") ||
            playServicesNetworkCodeRegex.containsMatchIn(lowerMessage)
}
