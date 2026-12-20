package dev.abhibansal.tapeless

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Draws real pixels, the way [MainActivity.onShot] burns the overlay into a saved photo. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class OverlayViewTest {
    @Test fun aSavedPhotoShowsTheReticleTheLiveSegmentEndsAt() {
        val view = OverlayView(RuntimeEnvironment.getApplication())
        val density = view.resources.displayMetrics.density
        val photo = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLACK) }
        val centre = OverlayFrame.Pt(200f, 200f)
        val frame = OverlayFrame(
            dots = listOf(OverlayFrame.Pt(20f, 200f)),
            live = OverlayFrame.Segment(OverlayFrame.Pt(20f, 200f), centre, "18 cm"),
            reticle = OverlayFrame.Reticle(centre.x, centre.y, ok = true, snapped = false),
        )

        view.drawScene(Canvas(photo), frame)

        // The unsnapped 22 dp ring, on the side of the reticle the live segment doesn't reach.
        val ring = photo.getPixel((centre.x + 22 * density).toInt(), centre.y.toInt())
        assertTrue("ring pixel was #%08X".format(ring), Color.red(ring) > 200 && Color.green(ring) > 200 && Color.blue(ring) > 200)
    }
}
