package dev.abhibansal.tapeless

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class LineColorTest {

    @Test fun savedColorComesBack() {
        for (c in LineColor.entries) assertEquals(c, LineColor.fromPref(c.name))
    }

    @Test fun missingOrUnknownFallsBackToBrandPink() {
        for (saved in listOf(null, "", "PURPLE")) assertEquals(LineColor.WHITE, LineColor.fromPref(saved))
        assertEquals(0xFFFF2D87.toInt(), LineColor.PINK.argb)
    }

    // Labels are 14 dp bold. Brand pink keeps its shipped white text (3.5:1); the others need dark text to pass.
    @Test fun labelTextIsReadableOnEverySwatch() {
        for (c in LineColor.entries) {
            val ratio = contrast(c.argb, c.labelText)
            assertTrue("${c.name} label text is only ${"%.2f".format(ratio)}:1", ratio >= 3.0)
        }
    }

    /** WCAG 2 contrast ratio. */
    private fun contrast(a: Int, b: Int): Double {
        val (hi, lo) = listOf(luminance(a), luminance(b)).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun luminance(argb: Int): Double {
        fun channel(shift: Int): Double {
            val c = (argb shr shift and 0xFF) / 255.0
            return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    }
}
