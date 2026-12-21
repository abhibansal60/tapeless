package dev.abhibansal.tapeless

import android.content.ContextWrapper
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.util.DisplayMetrics
import com.google.ar.core.TrackingFailureReason
import com.google.ar.core.TrackingState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Runs the real frame loop against [FakeArWorld] and checks what the user sees. Tapeless 1.0 shipped with + never
 * placing a first point because no test reached this class, and the emulator can't place points.
 */
class MeasureRendererTest {
    private val world = FakeArWorld(WIDTH, HEIGHT)
    private val ui = Screen()
    private val renderer = MeasureRenderer(1f, { world.session }, { 0 }, ui).apply {
        onSurfaceChanged(null, WIDTH, HEIGHT)
        start()
    }

    private fun frame(): OverlayFrame {
        renderer.onDrawFrame(null)
        return ui.shown
    }

    private fun place(): OverlayFrame {
        renderer.place()
        return frame()
    }

    private fun placeAt(x: Float, y: Float): OverlayFrame {
        world.aimAt(x, y)
        return place()
    }

    private val OverlayFrame.lengths get() = segments.map { it.label }
    private val sep = decimalSeparator() // lengths follow the machine's locale, e.g. "2,02 m" in German

    @Test fun plusPlacesTheFirstPoint() {
        assertTrue(frame().canPlace)
        val f = place()
        assertEquals(1, f.dots.size)
        assertTrue(f.canFinish)
    }

    @Test fun twoPointsThirtyCentimetresApartMeasure30cm() {
        placeAt(0f, 0f)
        assertEquals(listOf("30 cm"), placeAt(0.3f, 0f).lengths)
    }

    @Test fun finishEndsTheChainAndTheNextPointStartsANewOne() {
        placeAt(0f, 0f)
        placeAt(0.3f, 0f)
        renderer.finish()
        placeAt(0.3f, 0.2f) // joined to the last chain, this would add a 20 cm segment
        assertEquals(listOf("30 cm", "40 cm"), placeAt(0.3f, 0.6f).lengths)
    }

    @Test fun placingOnAnEarlierPointClosesTheLoop() {
        placeAt(0f, 0f)
        placeAt(0.3f, 0f)
        placeAt(0.3f, 0.4f)
        world.aimAt(0.01f, 0.01f) // 14 px from the first point, inside the 40 dp snap
        val aimed = frame()
        assertTrue(aimed.reticle.snapped)
        assertTrue(aimed.canPlace)
        val closed = place()
        assertEquals(listOf("30 cm", "40 cm", "50 cm"), closed.lengths)
        assertEquals(3, closed.dots.size)
    }

    @Test fun theJustPlacedPointCannotBePlacedAgain() {
        placeAt(0f, 0f)
        placeAt(0.3f, 0f)
        val onIt = frame()
        assertTrue(onIt.reticle.snapped)
        assertFalse(onIt.canPlace)
        val after = place()
        assertEquals(listOf("30 cm"), after.lengths)
        assertEquals(2, after.dots.size)
    }

    @Test fun aPausedLastPointAsksToPointBackAtItAndDisablesPlus() {
        placeAt(0f, 0f)
        world.aimAt(0.3f, 0f)
        world.anchors.last().state = TrackingState.PAUSED
        val lost = frame()
        assertEquals(Coaching.FIND_LAST_POINT, lost.coaching)
        assertFalse(lost.canPlace)
        assertNull(lost.live)
        assertTrue(lost.dots.isEmpty()) // its pose may be wrong, so it is not drawn
        assertFalse(place().placed)

        world.anchors.last().state = TrackingState.TRACKING
        val back = frame()
        assertNull(back.coaching)
        assertEquals(listOf("30 cm"), place().lengths)
    }

    @Test fun eachPlacementTicksOnce() {
        placeAt(0f, 0f)
        frame() // the reticle now sits on the new point
        assertEquals(listOf(Haptic.PLACE), ui.haptics)
        placeAt(0.3f, 0f)
        frame()
        assertEquals(listOf(Haptic.PLACE, Haptic.PLACE), ui.haptics)
    }

    @Test fun findingASurfaceAndSnappingToAPointEachTick() {
        world.hits = false
        frame()
        assertEquals(emptyList<Haptic>(), ui.haptics)
        world.hits = true
        frame()
        assertEquals(listOf(Haptic.SURFACE), ui.haptics)
        placeAt(0f, 0f)
        placeAt(0.3f, 0f)
        world.aimAt(0.15f, 0f) // between the points, on the bare surface
        frame()
        ui.haptics.clear()
        world.aimAt(0.01f, 0f) // inside the snap of the first point
        frame()
        frame()
        assertEquals(listOf(Haptic.SNAP), ui.haptics)
    }

    @Test fun theFarCornerOfATileOutsideTheDetectedOutlineStillPlaces() {
        placeAt(0f, 0f)
        world.inOutline = false
        world.aimAt(0.3f, 0f)
        assertTrue(frame().canPlace)
        assertEquals(listOf("30 cm"), place().lengths)
    }

    @Test fun aBriefMissKeepsPlusOnThenGivesUp() {
        placeAt(0f, 0f)
        world.aimAt(0.3f, 0f)
        frame()
        world.hits = false
        repeat(HOLD_FRAMES) { assertTrue("frame $it", frame().canPlace) }
        val lost = frame()
        assertFalse(lost.canPlace)
        assertEquals(Coaching.FIND_SURFACE, lost.coaching)
        assertEquals(1, place().dots.size)
    }

    @Test fun pressingPlusDuringAMissPlacesOnTheNextHit() {
        placeAt(0f, 0f)
        world.aimAt(0.3f, 0f)
        frame()
        world.hits = false
        assertEquals(1, place().dots.size) // held: the press waits instead of using an old hit
        world.hits = true
        assertEquals(listOf("30 cm"), frame().lengths)
    }

    @Test fun aPressDuringAMissIsDroppedWhenTheSurfaceIsLost() {
        placeAt(0f, 0f)
        world.aimAt(0.3f, 0f)
        frame()
        world.hits = false
        place()
        repeat(HOLD_FRAMES) { frame() }
        world.hits = true
        assertEquals(1, frame().dots.size)
    }

    private fun holdUntilLastFrame() {
        placeAt(0f, 0f)
        world.aimAt(0.3f, 0f)
        frame()
        world.hits = false
        repeat(HOLD_FRAMES) { assertTrue(frame().canPlace) }
    }

    @Test fun aTapOnTheLastHeldFrameWaitsForAFreshHit() {
        holdUntilLastFrame()
        renderer.place()
        repeat(HOLD_FRAMES) { assertEquals(1, frame().dots.size) }
        world.hits = true
        assertEquals(listOf("30 cm"), frame().lengths)
    }

    @Test fun repeatedTapsCannotKeepAStaleTargetAlive() {
        holdUntilLastFrame()
        repeat(HOLD_FRAMES) { assertTrue(place().canPlace) }
        assertFalse(place().canPlace)
        world.hits = true
        assertEquals(1, frame().dots.size)
    }

    @Test fun losingTheLastPointCancelsAPendingTap() {
        holdUntilLastFrame()
        place()
        world.anchors.last().state = TrackingState.PAUSED
        frame()
        world.anchors.last().state = TrackingState.TRACKING
        world.hits = true
        assertEquals(1, frame().dots.size)
    }

    @Test fun aPlaneFarBeyondItsOutlineIsNotTrusted() {
        world.inOutline = false
        world.aimAt(1.5f, 0f) // 1.5 m from a 20 cm plane
        val f = frame()
        assertFalse(f.canPlace)
        assertEquals(Coaching.FIND_SURFACE, f.coaching)
    }

    @Test fun aLongNarrowPlaneIsNotTrustedFarPastItsShortSide() {
        world.planeX = 3f // 3 m along world x
        world.planeZ = 0.2f // 20 cm along world y
        world.inOutline = false
        world.aimAt(1.2f, 0f) // along the long side, inside its half-length plus the margin
        assertTrue(frame().canPlace)
        world.aimAt(0f, 0.8f) // 0.7 m past the short edge; a circle sized by the long side would accept it
        repeat(HOLD_FRAMES) { frame() } // outlast the hold of the last good target
        assertFalse(frame().canPlace)
    }

    @Test fun aPressWaitingThroughAMissDoesNotLandAfterUndo() {
        placeAt(0f, 0f)
        placeAt(0.3f, 0f)
        world.aimAt(0.6f, 0f)
        frame()
        world.hits = false
        place()
        renderer.undo()
        world.hits = true
        assertEquals(1, frame().dots.size)
    }

    @Test fun aHeldTargetDoesNotOutliveUndo() {
        placeAt(0f, 0f)
        world.hits = false
        renderer.undo()
        assertEquals(0, place().dots.size)
    }

    // Measuring a room: place a point, walk on with the phone aimed ahead, and the first point ends up behind the camera.
    @Test fun aSegmentKeepsItsLengthAfterWalkingPastItsFirstPoint() {
        placeAt(0.3f, 0f) // (0.3, 0, -1)
        world.aimAt(0f, 0f)
        world.walkTo(-2f) // 1 m past the first point; the surface ahead is now at z = -3
        val walking = frame()
        assertEquals("2${sep}02 m", walking.live?.label)
        assertOnScreen(walking.live!!.at)

        val placed = place()
        assertEquals(listOf("2${sep}02 m"), placed.lengths)
        assertOnScreen(placed.segments.single().at)
    }

    @Test fun aSegmentKeepsItsLengthWhenItsLaterPointIsBehind() {
        world.walkTo(-3f)
        placeAt(0f, 0f) // (0, 0, -4)
        world.walkTo(0f)
        placeAt(0.3f, 0f) // (0.3, 0, -1)
        world.walkTo(-2f) // past the second point, facing the first
        val s = frame().segments.single()
        assertEquals("3${sep}01 m", s.label)
        assertOnScreen(s.at)
        assertTrue("${s.b} should run off the left edge toward the point behind", s.b.x < 0f)
    }

    @Test fun aSegmentWhollyBehindTheCameraIsNotDrawn() {
        placeAt(0f, 0f)
        placeAt(0.3f, 0f)
        world.walkTo(-2f)
        val f = frame()
        assertEquals(emptyList<String>(), f.lengths)
        assertEquals("2${sep}00 m", f.live?.label) // from the last point, behind, to the surface ahead
    }

    @Test fun aSegmentFullyOnScreenIsLabelledAtItsMiddle() {
        placeAt(0f, 0f)
        val s = placeAt(0.3f, 0f).segments.single()
        assertEquals(OverlayFrame.Pt((s.a.x + s.b.x) / 2, (s.a.y + s.b.y) / 2), s.at)
    }

    private fun assertOnScreen(p: OverlayFrame.Pt) {
        assertTrue("$p is off screen", p.x in 0f..WIDTH.toFloat() && p.y in 0f..HEIGHT.toFloat())
    }

    // Lengths are canvas text, so TalkBack hears them only through these.
    @Test fun talkBackCanReadEveryLengthOnScreen() {
        assertNull(frame().spokenLengths { "Total $it" })
        placeAt(0f, 0f)
        placeAt(0.3f, 0f)
        val f = placeAt(0.3f, 0.4f)
        assertEquals("30 cm, 40 cm, Total 70 cm", f.spokenLengths { "Total $it" })
    }

    // TalkBack re-reads a focused view's description on every change, so MainActivity refreshes it only when this changes.
    @Test fun theMeasurementChangesWithUnitsButNotWithRounding() {
        placeAt(0f, 0f)
        val metric = placeAt(0.3f, 0f)
        val nudged = metric.copy(segments = metric.segments.map { it.copy(label = "30${sep}5 cm") })
        assertEquals(metric.measurement, nudged.measurement)
        renderer.units = UnitSystem.IMPERIAL
        val imperial = frame()
        assertEquals(listOf("11¾ in"), imperial.lengths)
        assertNotEquals(metric.measurement, imperial.measurement)
    }

    @Test fun theRendererReportsEachSuccessfulPlacementForOneFrame() {
        val first = placeAt(0f, 0f)
        assertTrue(first.placed)
        assertNull(first.placedLength) // a chain's first point: "Point placed"
        assertFalse(frame().placed)
        assertEquals("30 cm", placeAt(0.3f, 0f).placedLength)
        assertFalse(place().placed) // refused: the reticle sits on the point just placed
    }

    // ARCore's close() can take seconds, and onDestroy calls this on the UI thread.
    @Test fun closeDoesNotWaitForTheSessionToClose() {
        val release = CountDownLatch(1)
        val closed = CountDownLatch(1)
        world.onClose = {
            release.await(5, TimeUnit.SECONDS)
            closed.countDown()
        }
        renderer.close()
        assertEquals(1L, closed.count)
        release.countDown()
        assertTrue(closed.await(5, TimeUnit.SECONDS))
    }

    @Test fun anAppSwitchHidesUntrackedChainsUntilTheyTrackAgain() {
        placeAt(0f, 0f)
        placeAt(0.3f, 0f)
        placeAt(0.3f, 0.4f)
        renderer.finish()
        placeAt(-0.5f, 0f)
        placeAt(-0.5f, 0.2f)
        renderer.pause()
        renderer.start()
        world.anchors.take(3).forEach { it.state = TrackingState.PAUSED }
        world.aimAt(-0.5f, 0.5f)
        val back = frame()
        assertEquals(listOf("20 cm"), back.lengths)
        assertEquals(Coaching.FIND_POINTS, back.coaching)
        assertEquals("20 cm", back.spokenLengths { "Total $it" })
        assertTrue(back.totals.isEmpty())
        assertEquals(2, back.dots.size)
        assertEquals("30 cm", back.live?.label) // the independent chain still measures
        assertTrue(back.canPlace)

        world.anchors.forEach { it.state = TrackingState.TRACKING }
        val relocalised = frame()
        assertEquals(listOf("30 cm", "40 cm", "20 cm"), relocalised.lengths)
        assertEquals(listOf("70 cm"), relocalised.totals.map { it.text })
        assertEquals(5, relocalised.dots.size)
        assertNotEquals(back.measurement, relocalised.measurement)
    }

    @Test fun aPausedMiddlePointHidesOnlyItsSegmentsAndTheTotal() {
        placeAt(0f, 0f)
        placeAt(0.3f, 0f)
        placeAt(0.3f, 0.4f)
        placeAt(0f, 0.4f)
        world.anchors[1].state = TrackingState.PAUSED
        world.aimAt(0f, 0.8f)
        val f = frame()
        assertEquals(listOf("30 cm"), f.lengths) // only the segment between two tracking points
        assertTrue(f.totals.isEmpty())
        assertEquals(3, f.dots.size)
        assertEquals("40 cm", f.live?.label)
        assertTrue(f.canPlace)
        assertEquals(Coaching.FIND_POINTS, f.coaching)
    }

    @Test fun talkBackRefreshesWhenDifferentPointsRecoverWithTheSameNumberOfLabels() {
        placeAt(0f, 0f)
        placeAt(0.3f, 0f)
        placeAt(0.3f, 0.4f)
        renderer.finish()
        world.anchors.first().state = TrackingState.PAUSED
        val first = frame()
        world.anchors.first().state = TrackingState.TRACKING
        world.anchors.last().state = TrackingState.PAUSED
        val next = frame()
        assertEquals("40 cm", first.spokenLengths { it })
        assertEquals("30 cm", next.spokenLengths { it })
        assertNotEquals(first.measurement, next.measurement)
    }

    @Test fun aHeldSnapCannotReuseAnUntrackedAnchor() {
        for (lost in listOf(TrackingState.PAUSED, TrackingState.STOPPED)) {
            renderer.clear()
            world.hits = true
            placeAt(0f, 0f)
            placeAt(0.3f, 0f)
            world.aimAt(0f, 0f)
            assertTrue(frame().reticle.snapped)
            world.anchors[world.anchors.size - 2].state = lost
            world.hits = false
            val f = frame()
            assertFalse(f.canPlace)
            assertNull(f.live)
            val tapped = place()
            assertFalse("$lost snap was reused, length = ${tapped.placedLength}", tapped.placed)
        }
    }

    @Test fun losingAnOlderPointDoesNotSuggestUndoingGoodPointsOrMaskSurfaceGuidance() {
        placeAt(0f, 0f)
        placeAt(0.3f, 0f)
        renderer.finish()
        placeAt(-0.5f, 0f)
        placeAt(-0.5f, 0.2f)
        world.anchors.first().state = TrackingState.STOPPED
        world.aimAt(-0.5f, 0.5f)
        val f = frame()
        assertEquals(Coaching.OLDER_POINT_LOST, f.coaching)
        assertEquals(listOf("20 cm"), f.lengths)
        assertTrue(f.canPlace)
        world.hits = false
        repeat(16) { frame() }
        assertEquals(Coaching.FIND_SURFACE, frame().coaching)
    }

    @Test fun aStoppedLastPointDisablesPlusAndTheLiveSegment() {
        placeAt(0f, 0f)
        placeAt(0.3f, 0f)
        world.anchors.last().state = TrackingState.STOPPED
        world.aimAt(0.3f, 0.4f)
        val f = frame()
        assertFalse(f.canPlace)
        assertNull(f.live)
        assertTrue(f.lengths.isEmpty())
        assertEquals(1, f.dots.size)
        assertEquals(Coaching.POINT_LOST, f.coaching)
        assertFalse(place().placed)
    }

    @Test fun losingCameraTrackingHidesAllGeometryAndCoaches() {
        placeAt(0f, 0f)
        placeAt(0.3f, 0f)
        placeAt(0.3f, 0.4f)
        world.cameraState = TrackingState.PAUSED
        world.failure = TrackingFailureReason.EXCESSIVE_MOTION
        val lost = frame()
        assertTrue(lost.segments.isEmpty())
        assertTrue(lost.dots.isEmpty())
        assertTrue(lost.totals.isEmpty())
        assertNull(lost.live)
        assertFalse(lost.canPlace)
        assertEquals(Coaching.TOO_FAST, lost.coaching)

        world.cameraState = TrackingState.TRACKING
        world.failure = TrackingFailureReason.NONE
        assertEquals(listOf("30 cm", "40 cm"), frame().lengths)
    }

    @Test fun aSavedPhotoShowsTheReticleTheLiveSegmentEndsAt() {
        placeAt(0f, 0f)
        world.aimAt(0.3f, 0f)
        val f = frame() // onShot gets this same frame
        val live = f.live!!
        assertEquals(f.reticle.x, live.b.x, 0.5f)
        assertEquals(f.reticle.y, live.b.y, 0.5f)

        val photo = RecordingCanvas()
        photoOverlay().drawScene(photo, f) // what MainActivity.onShot burns into the photo
        assertTrue(photo.lines.isNotEmpty())
        // The unsnapped reticle ring is 22 dp; density is 1 here.
        assertTrue(photo.circles.toString(), Triple(f.reticle.x, f.reticle.y, 22f) in photo.circles)
    }

    /** OverlayView on the JVM: android.jar returns defaults, so only the density needs a real value. */
    private fun photoOverlay(): OverlayView {
        val metrics = DisplayMetrics().apply { density = 1f }
        @Suppress("DEPRECATION")
        val res = object : Resources(null, null, null) {
            override fun getDisplayMetrics() = metrics
        }
        return OverlayView(object : ContextWrapper(null) {
            override fun getResources() = res
        })
    }

    private class RecordingCanvas : Canvas() {
        val lines = mutableListOf<List<Float>>()
        val circles = mutableListOf<Triple<Float, Float, Float>>()

        override fun drawLine(startX: Float, startY: Float, stopX: Float, stopY: Float, paint: Paint) {
            lines += listOf(startX, startY, stopX, stopY)
        }

        override fun drawCircle(cx: Float, cy: Float, radius: Float, paint: Paint) {
            circles += Triple(cx, cy, radius)
        }
    }

    private class Screen : MeasureListener {
        var shown = OverlayFrame()
        val haptics = mutableListOf<Haptic>()

        override fun onFrame(frame: OverlayFrame) {
            shown = frame
        }

        override fun onHaptic(kind: Haptic) {
            haptics += kind
        }

        override fun onError(error: Throwable) = throw AssertionError(error)
        override fun onShot(bitmap: Bitmap, frame: OverlayFrame) = Unit
    }

    private companion object {
        // At 1 m with this camera, 1 cm is 10 px and the 40 dp snap (density 1) is 4 cm.
        const val WIDTH = 1000
        const val HEIGHT = 2000
        const val HOLD_FRAMES = 15 // MeasureRenderer.HOLD_FRAMES
    }
}
