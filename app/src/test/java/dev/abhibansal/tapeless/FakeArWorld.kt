package dev.abhibansal.tapeless

import com.google.ar.core.Anchor
import com.google.ar.core.Camera
import com.google.ar.core.Frame
import com.google.ar.core.HitResult
import com.google.ar.core.LightEstimate
import com.google.ar.core.Plane
import com.google.ar.core.Pose
import com.google.ar.core.Session
import com.google.ar.core.Trackable
import com.google.ar.core.TrackingFailureReason
import com.google.ar.core.TrackingState
import com.google.ar.core.exceptions.DeadlineExceededException

/**
 * ARCore without the native library, for driving [MeasureRenderer] on the JVM. The camera looks straight down -z at
 * a flat surface 1 m away, and [aimAt] slides it sideways so the screen centre lands on the surface at (x, y).
 * [walkTo] moves the camera along -z, and the surface it hits stays 1 m ahead, so earlier points can end up behind it.
 * ARCore's classes have protected no-arg constructors; every method the renderer calls is overridden here.
 */
class FakeArWorld(private val width: Int, private val height: Int) {
    private var x = 0f
    private var y = 0f
    private var z = 0f
    val anchors = mutableListOf<FakeAnchor>()
    /** False: the aimed spot is on the plane but outside its detected outline. */
    var inOutline = true
    /** False: the hit test finds nothing, as on a shiny tile for a frame or two. */
    var hits = true
    private var frameNo = 0
    var planeX = 0.2f
    var planeZ = 0.2f
    /** The camera's own tracking, e.g. PAUSED with [failure] while the phone moves too fast. */
    var cameraState = TrackingState.TRACKING
    var failure = TrackingFailureReason.NONE
    var onClose: () -> Unit = {}

    fun aimAt(x: Float, y: Float) {
        this.x = x
        this.y = y
    }

    fun walkTo(z: Float) {
        this.z = z
    }

    private val camera = object : Camera() {
        override fun getTrackingState() = cameraState
        override fun getTrackingFailureReason() = failure
        override fun getPose() = pose(x, y, z)

        override fun getViewMatrix(m: FloatArray, o: Int) {
            m.fill(0f, o, o + 16)
            m[o] = 1f
            m[o + 5] = 1f
            m[o + 10] = 1f
            m[o + 15] = 1f
            m[o + 12] = -x
            m[o + 13] = -y
            m[o + 14] = -z
        }

        // 90 degree vertical field of view.
        override fun getProjectionMatrix(m: FloatArray, o: Int, near: Float, far: Float) {
            m.fill(0f, o, o + 16)
            m[o] = height.toFloat() / width
            m[o + 5] = 1f
            m[o + 10] = -(far + near) / (far - near)
            m[o + 11] = -1f
            m[o + 14] = -2f * far * near / (far - near)
        }
    }

    private val surface = object : Plane() {
        override fun isPoseInPolygon(pose: Pose) = inOutline
        override fun getTrackingState() = TrackingState.TRACKING
        override fun getSubsumedBy(): Plane? = null
        // Found around the origin, 20 cm square unless a test makes it long and narrow.
        // Turned 90 degrees about x so its normal (+y) faces the camera (+z): plane x = world x, plane z = -world y.
        override fun getCenterPose() = Pose(floatArrayOf(0f, 0f, -1f), floatArrayOf(0.70710677f, 0f, 0f, 0.70710677f))
        override fun getExtentX() = planeX
        override fun getExtentZ() = planeZ
    }

    private val light = object : LightEstimate() {
        override fun getState() = LightEstimate.State.NOT_VALID
    }

    private val frame = object : Frame() {
        override fun getCamera(): Camera = this@FakeArWorld.camera
        override fun getLightEstimate(): LightEstimate = light
        override fun hasDisplayGeometryChanged() = false
        override fun getTimestamp() = 0L // no camera image, so the background draws nothing

        // The renderer only hit-tests the screen centre.
        override fun hitTest(xPx: Float, yPx: Float): List<HitResult> = if (!hits) emptyList() else listOf(
            object : HitResult() {
                private val at = pose(x, y, z - 1f)
                private val madeIn = frameNo
                override fun getHitPose() = at
                override fun getTrackable(): Trackable = surface
                override fun createAnchor(): Anchor {
                    // ARCore: "if the hit result originates from an old Frame".
                    if (madeIn != frameNo) throw DeadlineExceededException()
                    return FakeAnchor(at).also { anchors += it }
                }
            },
        )
    }

    val session: Session = object : Session() {
        override fun resume() = Unit
        override fun pause() = Unit
        override fun close() = onClose()
        override fun setDisplayGeometry(rotation: Int, widthPx: Int, heightPx: Int) = Unit
        override fun setCameraTextureName(textureId: Int) = Unit
        override fun update(): Frame = frame.also { frameNo++ }
    }
}

class FakeAnchor(private val pose: Pose) : Anchor() {
    var state = TrackingState.TRACKING

    override fun getPose() = pose
    override fun getTrackingState() = state
    override fun detach() {
        state = TrackingState.STOPPED
    }

    // ARCore compares native handles, which every fake shares.
    override fun equals(other: Any?) = this === other
    override fun hashCode() = System.identityHashCode(this)
}

private fun pose(x: Float, y: Float, z: Float) = Pose(floatArrayOf(x, y, z), floatArrayOf(0f, 0f, 0f, 1f))
