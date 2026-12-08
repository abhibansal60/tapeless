package dev.abhibansal.tapeless

import org.junit.Assert.assertEquals
import org.junit.Test

class Vec3Test {
    @Test fun distance() {
        assertEquals(5f, Vec3(0f, 0f, 0f).distanceTo(Vec3(3f, 4f, 0f)), 1e-6f)
        assertEquals(3f, Vec3(1f, 1f, 1f).distanceTo(Vec3(1f, 1f, 4f)), 1e-6f)
    }

    @Test fun pathLengthSumsSegments() {
        val p = listOf(Vec3(0f, 0f, 0f), Vec3(3f, 4f, 0f), Vec3(3f, 4f, 2f))
        assertEquals(7f, pathLength(p), 1e-6f)
        assertEquals(0f, pathLength(emptyList()), 0f)
        assertEquals(0f, pathLength(p.take(1)), 0f)
    }
}
