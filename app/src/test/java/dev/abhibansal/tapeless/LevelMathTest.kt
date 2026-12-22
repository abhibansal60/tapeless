package dev.abhibansal.tapeless

import dev.abhibansal.tapeless.LevelReading.Edge
import dev.abhibansal.tapeless.LevelReading.Flat
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LevelMathTest {
    private val g = 9.81f
    private fun rad(d: Double) = Math.toRadians(d)

    private fun edge(r: LevelReading) = (r as Edge).angle
    private fun flat(r: LevelReading) = r as Flat

    @Test fun uprightPortraitIsEdgeZero() {
        assertEquals(0f, edge(readLevel(0f, g, 0f)), 1e-4f)
    }

    @Test fun landscapeIsEdgeZeroToo() {
        assertEquals(0f, edge(readLevel(g, 0f, 0f)), 1e-3f)
        assertEquals(0f, edge(readLevel(-g, 0f, 0f)), 1e-3f)
        assertEquals(0f, edge(readLevel(0f, -g, 0f)), 1e-3f)
    }

    @Test fun tiltedUprightReportsAngleFromVertical() {
        val a = rad(5.0)
        assertEquals(5f, edge(readLevel((g * sin(a)).toFloat(), (g * cos(a)).toFloat(), 0f)), 1e-3f)
        assertEquals(-5f, edge(readLevel((-g * sin(a)).toFloat(), (g * cos(a)).toFloat(), 0f)), 1e-3f)
    }

    @Test fun tiltedLandscapeReportsAngleFromHorizontalHold() {
        val a = rad(3.0)
        assertEquals(3f, edge(readLevel((g * cos(a)).toFloat(), (-g * sin(a)).toFloat(), 0f)), 1e-3f)
    }

    @Test fun flatFaceUpAndDownIsBubble() {
        val up = flat(readLevel(0f, 0f, g))
        assertEquals(0f, up.x, 1e-4f)
        assertEquals(0f, up.y, 1e-4f)
        assertTrue(readLevel(0f, 0f, -g) is Flat)
    }

    @Test fun flatTiltAnglesPerAxis() {
        val a = rad(2.0)
        val r = flat(readLevel((g * sin(a)).toFloat(), 0f, (g * cos(a)).toFloat()))
        assertEquals(2f, r.x, 1e-3f)
        assertEquals(0f, r.y, 1e-4f)
    }

    @Test fun switchesToEdgeBeyond45DegreesFromFlat() {
        val flatish = rad(40.0)
        val edgeish = rad(50.0)
        assertTrue(readLevel(0f, (g * sin(flatish)).toFloat(), (g * cos(flatish)).toFloat()) is Flat)
        assertTrue(readLevel(0f, (g * sin(edgeish)).toFloat(), (g * cos(edgeish)).toFloat()) is Edge)
    }

    @Test fun zeroingSubtractsSameKind() {
        assertEquals(Flat(0.5f, 1f), Flat(1.5f, -1f).relativeTo(Flat(1f, -2f)))
        assertEquals(4f, edge(Edge(5f).relativeTo(Edge(1f))), 1e-5f)
    }

    @Test fun zeroingIgnoredForDifferentKindOrNull() {
        assertEquals(Edge(5f), Edge(5f).relativeTo(Flat(1f, 1f)))
        assertEquals(Flat(1f, 1f), Flat(1f, 1f).relativeTo(Edge(5f)))
        assertEquals(Edge(5f), Edge(5f).relativeTo(null))
    }

    // Audit L10: a flat zero does not apply on an edge, so the hint must not say "Zeroed" there,
    // and a tap there zeroes the edge instead of clearing a zero the user cannot see.
    @Test fun zeroOnlyCountsInTheModeItWasTakenIn() {
        val flatZero = Flat(1f, -2f)
        assertTrue(Flat(3f, 3f).isZeroedBy(flatZero))
        assertFalse(Edge(5f).isZeroedBy(flatZero))
        assertFalse(Flat(3f, 3f).isZeroedBy(Edge(5f)))
        assertFalse(Edge(5f).isZeroedBy(null))

        assertEquals(Edge(5f), Edge(5f).tapZero(flatZero))
        assertEquals(null, Flat(3f, 3f).tapZero(flatZero))
        assertEquals(Flat(3f, 3f), Flat(3f, 3f).tapZero(null))
    }

    // Switching between flat and edge clears the zero, so it does not come back on return.
    @Test fun switchingModeClearsTheZero() {
        val flatZero = Flat(1f, -2f)
        assertEquals(flatZero, Flat(3f, 3f).keptZero(flatZero))
        assertEquals(null, Edge(5f).keptZero(flatZero))
        assertEquals(null, Flat(3f, 3f).keptZero(Edge(5f)))
        assertEquals(null, Flat(3f, 3f).keptZero(null))
    }

    @Test fun edgeZeroWrapsAcrossQuarterTurn() {
        assertEquals(-40f, edge(Edge(-44f).relativeTo(Edge(-4f))), 1e-4f)
        assertEquals(-1f, edge(Edge(44f).relativeTo(Edge(-45f))), 1e-4f)
    }

    @Test fun levelWithinPointTwoDegrees() {
        assertTrue(Flat(0.2f, -0.2f).isLevel())
        assertFalse(Flat(0.3f, 0f).isLevel())
        assertTrue(Edge(-0.1f).isLevel())
        assertFalse(Edge(0.5f).isLevel())
    }

    @Test fun screenAxesFollowDisplayRotation() {
        assertEquals(1f to 2f, toScreenAxes(1f, 2f, 0))
        assertEquals(-2f to 1f, toScreenAxes(1f, 2f, 1))
        assertEquals(-1f to -2f, toScreenAxes(1f, 2f, 2))
        assertEquals(2f to -1f, toScreenAxes(1f, 2f, 3))
    }

    // LevelView draws its reading on a canvas; TalkBack gets this text as the view's state.
    @Test fun talkBackHearsTheShownReading() {
        assertEquals("X 0.3°   Y -1.2°", Flat(0.31f, -1.24f).text(Locale.ROOT))
        assertEquals("2.4°", Edge(2.4f).text(Locale.ROOT))
        assertEquals("X 0.0°   Y 0.0°", Flat(1.5f, -0.5f).relativeTo(Flat(1.5f, -0.5f)).text(Locale.ROOT))
    }

    @Test fun readingUsesTheLocaleDecimalSeparatorAndNeverMinusZero() {
        assertEquals("X 0,3°   Y 0,0°", Flat(0.31f, -0.04f).text(Locale.GERMANY))
        assertEquals("-2,4°", Edge(-2.4f).text(Locale.GERMANY))
    }
}
