package com.focusguard.app.feature.auth.data

import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class GoogleCredentialFallbackTest {

    @Test
    fun `GetGoogleIdOption success does not use the fallback`() = runTest {
        val attempts = mutableListOf<GoogleSignInOptionKind>()

        val result = fetchGoogleCredentialWithFallback { kind -> attempts += kind; "token" }

        assertEquals("token", result)
        assertEquals(listOf(GoogleSignInOptionKind.GOOGLE_ID), attempts)
    }

    @Test
    fun `NoCredentialException retries with GetSignInWithGoogleOption`() = runTest {
        val attempts = mutableListOf<GoogleSignInOptionKind>()

        val result = fetchGoogleCredentialWithFallback { kind ->
            attempts += kind
            if (kind == GoogleSignInOptionKind.GOOGLE_ID) throw NoCredentialException("no account")
            "fallback-token"
        }

        assertEquals("fallback-token", result)
        assertEquals(
            listOf(GoogleSignInOptionKind.GOOGLE_ID, GoogleSignInOptionKind.SIGN_IN_WITH_GOOGLE),
            attempts
        )
    }

    @Test
    fun `cancelling the fallback sheet propagates the cancellation`() = runTest {
        try {
            fetchGoogleCredentialWithFallback<String> { kind ->
                if (kind == GoogleSignInOptionKind.GOOGLE_ID) throw NoCredentialException("no account")
                throw GetCredentialCancellationException("user cancelled")
            }
            fail("expected cancellation")
        } catch (e: GetCredentialCancellationException) {
            assertTrue(e.message.orEmpty().contains("cancelled"))
        }
    }

    @Test
    fun `cancelling the first sheet does not open the fallback`() = runTest {
        val attempts = mutableListOf<GoogleSignInOptionKind>()
        try {
            fetchGoogleCredentialWithFallback<String> { kind ->
                attempts += kind
                throw GetCredentialCancellationException("user cancelled")
            }
            fail("expected cancellation")
        } catch (_: GetCredentialCancellationException) {
            assertEquals(listOf(GoogleSignInOptionKind.GOOGLE_ID), attempts)
        }
    }
}
