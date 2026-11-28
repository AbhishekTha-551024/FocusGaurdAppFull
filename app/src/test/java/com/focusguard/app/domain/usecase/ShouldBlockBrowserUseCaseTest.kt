package com.focusguard.app.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShouldBlockBrowserUseCaseTest {

    private val useCase = ShouldBlockBrowserUseCase()

    @Test
    fun `supported browsers and non-browsers are always allowed`() {
        assertEquals(
            BrowserBlockDecision.Allow,
            useCase("com.android.chrome", "Chrome", BrowserSupportTier.SUPPORTED, true)
        )
        assertEquals(
            BrowserBlockDecision.Allow,
            useCase("com.brave.browser", "Brave", BrowserSupportTier.SUPPORTED, true)
        )
        assertEquals(
            BrowserBlockDecision.Allow,
            useCase("com.whatsapp", "WhatsApp", BrowserSupportTier.NON_BROWSER, true)
        )
    }

    @Test
    fun `unsupported and unknown browsers are blocked with supported list when setting is ON`() {
        val unsupported = useCase("com.kiwibrowser.browser", "Kiwi Browser", BrowserSupportTier.UNSUPPORTED, true)
        assertTrue(unsupported is BrowserBlockDecision.Block)
        assertTrue((unsupported as BrowserBlockDecision.Block).supportedBrowsersSummary.contains("Chrome"))

        val unknown = useCase("com.xsafe.browser", "XSafe Browser", BrowserSupportTier.UNKNOWN_BROWSER, true)
        assertTrue(unknown is BrowserBlockDecision.Block)
    }

    @Test
    fun `custom tabs and disabled setting never block`() {
        assertEquals(
            BrowserBlockDecision.Allow,
            useCase("com.kiwibrowser.browser", "Kiwi", BrowserSupportTier.UNSUPPORTED, blockUnsupportedBrowsersEnabled = false)
        )
        assertEquals(
            BrowserBlockDecision.Allow,
            useCase("com.kiwibrowser.browser", "Kiwi", BrowserSupportTier.UNSUPPORTED, blockUnsupportedBrowsersEnabled = true, isCustomTabOrInAppWebView = true)
        )
    }
}
