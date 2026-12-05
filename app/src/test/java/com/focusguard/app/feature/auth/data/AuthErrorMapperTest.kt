package com.focusguard.app.feature.auth.data

import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.focusguard.app.core.common.result.AppError
import com.focusguard.app.feature.auth.domain.repository.AuthErrorCodes
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class AuthErrorMapperTest {

    @Test
    fun mapsCancellationException() {
        val mapped = AuthErrorMapper.mapSignInError(GetCredentialCancellationException("User cancelled"))
        assertTrue(mapped is AppError.AuthError)
        assertEquals(AuthErrorCodes.CANCELLED, mapped.code)
    }

    @Test
    fun mapsCancellationMaskingReauthFailureToConfigError() {
        val mapped = AuthErrorMapper.mapSignInError(
            GetCredentialCancellationException("[16] Account reauth failed.")
        )
        assertTrue(mapped is AppError.AuthError)
        assertEquals(AuthErrorCodes.CONFIG_ERROR, mapped.code)
    }

    @Test
    fun mapsCancellationMaskingDeveloperErrorToConfigError() {
        val mapped = AuthErrorMapper.mapSignInError(GetCredentialCancellationException("[10] Developer console is not set up correctly."))
        assertEquals(AuthErrorCodes.CONFIG_ERROR, mapped.code)
    }

    @Test
    fun cancellationWithUnrelatedCodeStaysCancelled() {
        val mapped = AuthErrorMapper.mapSignInError(GetCredentialCancellationException("activity is cancelled by the user. [160]"))
        assertEquals(AuthErrorCodes.CANCELLED, mapped.code)
    }

    @Test
    fun mapsNoCredentialExceptionToNoAccount() {
        val mapped = AuthErrorMapper.mapSignInError(NoCredentialException("No credentials available"))
        assertTrue(mapped is AppError.AuthError)
        assertEquals(AuthErrorCodes.NO_ACCOUNT, mapped.code)
    }

    @Test
    fun mapsFirebaseNetworkExceptionAndIoExceptionToNetworkError() {
        val firebaseNet = AuthErrorMapper.mapSignInError(FirebaseNetworkException("Offline"))
        assertTrue(firebaseNet is AppError.NetworkError)
        assertEquals(AuthErrorCodes.NETWORK, firebaseNet.code)

        val ioNet = AuthErrorMapper.mapSignInError(IOException("Unable to resolve host"))
        assertTrue(ioNet is AppError.NetworkError)
        assertEquals(AuthErrorCodes.NETWORK, ioNet.code)
    }

    @Test
    fun mapsInterruptedAndNetworkMessagedCredentialExceptionsToNetworkError() {
        val interrupted = AuthErrorMapper.mapSignInError(GetCredentialInterruptedException("Interrupted"))
        assertTrue(interrupted is AppError.NetworkError)
        assertEquals(AuthErrorCodes.NETWORK, interrupted.code)

        val unknownWithNet = AuthErrorMapper.mapSignInError(
            GetCredentialUnknownException("7: Network error occurred")
        )
        assertTrue(unknownWithNet is AppError.NetworkError)
        assertEquals(AuthErrorCodes.NETWORK, unknownWithNet.code)
    }

    @Test
    fun mapsRevokedOrDisabledUserToRevokedError() {
        val disabled = AuthErrorMapper.mapSignInError(
            FirebaseAuthInvalidUserException("ERROR_USER_DISABLED", "Account disabled")
        )
        assertTrue(disabled is AppError.AuthError)
        assertEquals(AuthErrorCodes.REVOKED_OR_DISABLED, disabled.code)

        val deleted = AuthErrorMapper.mapSignInError(
            FirebaseAuthInvalidUserException("ERROR_USER_NOT_FOUND", "Account deleted")
        )
        assertTrue(deleted is AppError.AuthError)
        assertEquals(AuthErrorCodes.REVOKED_OR_DISABLED, deleted.code)
    }

    @Test
    fun mapsInvalidCredentialAndParsingExceptionToInvalidCredential() {
        val invalidCred = AuthErrorMapper.mapSignInError(
            FirebaseAuthInvalidCredentialsException("ERROR_INVALID_CREDENTIAL", "Malformed token")
        )
        assertTrue(invalidCred is AppError.AuthError)
        assertEquals(AuthErrorCodes.INVALID_CREDENTIAL, invalidCred.code)

        val parseError = AuthErrorMapper.mapSignInError(
            GoogleIdTokenParsingException(IllegalArgumentException("Malformed Google ID token bundle"))
        )
        assertTrue(parseError is AppError.AuthError)
        assertEquals(AuthErrorCodes.INVALID_CREDENTIAL, parseError.code)
    }

    @Test
    fun mapsProviderConfigAndUnsupportedToConfigError() {
        val providerErr = AuthErrorMapper.mapSignInError(
            GetCredentialProviderConfigurationException("Provider missing")
        )
        assertTrue(providerErr is AppError.AuthError)
        assertEquals(AuthErrorCodes.CONFIG_ERROR, providerErr.code)

        val unsupported = AuthErrorMapper.mapSignInError(
            GetCredentialUnsupportedException("Unsupported")
        )
        assertTrue(unsupported is AppError.AuthError)
        assertEquals(AuthErrorCodes.CONFIG_ERROR, unsupported.code)
    }

    @Test
    fun mapsDeveloperErrorMessageToConfigError() {
        val devErr = AuthErrorMapper.mapSignInError(
            GetCredentialUnknownException("[10] Developer console is not set up correctly")
        )
        assertTrue(devErr is AppError.AuthError)
        assertEquals(AuthErrorCodes.CONFIG_ERROR, devErr.code)
    }

    @Test
    fun mapsGenericExceptionToUnknownError() {
        val unknown = AuthErrorMapper.mapSignInError(IllegalStateException("Unexpected"))
        assertTrue(unknown is AppError.UnknownError)
        assertEquals(AuthErrorCodes.UNKNOWN, unknown.code)
    }

    @Test
    fun isRevokedOrDisabled_identifiesRevocationOnly_andIgnoresOfflineErrors() {
        assertTrue(
            AuthErrorMapper.isRevokedOrDisabled(
                FirebaseAuthInvalidUserException("ERROR_USER_DISABLED", "Disabled")
            )
        )
        assertTrue(
            AuthErrorMapper.isRevokedOrDisabled(
                FirebaseAuthException("ERROR_USER_TOKEN_EXPIRED", "Expired")
            )
        )
        assertFalse(AuthErrorMapper.isRevokedOrDisabled(FirebaseNetworkException("Offline")))
        assertFalse(AuthErrorMapper.isRevokedOrDisabled(IOException("Timeout")))
        assertFalse(AuthErrorMapper.isRevokedOrDisabled(IllegalStateException("Other")))
    }

    @Test
    fun isRevokedOrDisabled_boundsDeepCauseChain() {
        val root = RuntimeException("inner")
        var current: Throwable = root
        repeat(8) { current = RuntimeException("wrap", current) }
        assertFalse(AuthErrorMapper.isRevokedOrDisabled(current))
    }

    @Test
    fun ignoresTimestampsContainingSevenOrTenWithColon() {
        val tenTime = AuthErrorMapper.mapSignInError(
            GetCredentialUnknownException("Retry after 10:30 UTC")
        )
        assertEquals(AuthErrorCodes.UNKNOWN, tenTime.code)

        val sevenTime = AuthErrorMapper.mapSignInError(
            GetCredentialUnknownException("Maintenance ends at 7:00")
        )
        assertEquals(AuthErrorCodes.UNKNOWN, sevenTime.code)
    }
}
