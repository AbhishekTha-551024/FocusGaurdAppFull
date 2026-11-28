package com.focusguard.app.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class FocusColorsContrastTest {

    private fun luminance(color: Color): Double {
        fun channel(v: Float): Double {
            val c = v.toDouble()
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }

    private fun contrast(a: Color, b: Color): Double {
        val l1 = luminance(a)
        val l2 = luminance(b)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    @Test
    fun allTextAndSemanticPairsMeetWcagAaMinimumOnBothObsidianAndAmoled() {
        listOf(FocusObsidianColors, FocusAmoledColors).forEach { palette ->
            val surfaces = listOf(palette.background, palette.surface1, palette.surface2)
            surfaces.forEach { bg ->
                assertTrue("textPrimary CR < 4.5 on $bg", contrast(palette.textPrimary, bg) >= 4.5)
                assertTrue("textSecondary CR < 4.5 on $bg", contrast(palette.textSecondary, bg) >= 4.5)
                assertTrue("textMuted CR < 4.5 on $bg", contrast(palette.textMuted, bg) >= 4.5)
            }
            assertTrue("textDisabled CR < 4.5 on bg", contrast(palette.textDisabled, palette.background) >= 4.5)
            assertTrue("textDisabled CR < 4.5 on surface1", contrast(palette.textDisabled, palette.surface1) >= 4.5)
            assertTrue("onAccent CR < 4.5", contrast(palette.onAccent, palette.accent) >= 4.5)
            assertTrue("onSuccess CR < 4.5", contrast(palette.onSuccess, palette.success) >= 4.5)
            assertTrue("onWarning CR < 4.5", contrast(palette.onWarning, palette.warning) >= 4.5)
            assertTrue("onDanger CR < 4.5", contrast(palette.onDanger, palette.dangerFill) >= 4.5)
            assertTrue("accent on bg CR < 4.5", contrast(palette.accent, palette.background) >= 4.5)
            assertTrue("danger on surface1 CR < 4.5", contrast(palette.danger, palette.surface1) >= 4.5)
        }
    }
}
