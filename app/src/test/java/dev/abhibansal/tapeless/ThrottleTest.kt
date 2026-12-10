package dev.abhibansal.tapeless

import org.junit.Assert.assertEquals
import org.junit.Test

class ThrottleTest {
    @Test fun letsOneThroughPerGap() {
        val t = Throttle(1000)
        assertEquals(listOf(true, false, false, true, false), listOf(0L, 150L, 999L, 1000L, 1500L).map { t.allow(it) })
    }

    @Test fun theFirstAlwaysPasses() {
        assertEquals(true, Throttle(1000).allow(Long.MIN_VALUE))
    }

    // Audit L5: two shutter taps on different frames saved two photos and opened two share sheets.
    @Test fun theShutterThrottleRejectsASecondTapAfter250Milliseconds() {
        val shutter = Throttle(SHUTTER_GAP_MS)
        assertEquals(listOf(true, false), listOf(5_000L, 5_250L).map { shutter.allow(it) })
    }
}
