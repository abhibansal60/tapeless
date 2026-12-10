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
}
