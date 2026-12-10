package dev.abhibansal.tapeless

import android.content.Context
import android.graphics.Bitmap
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.google.ar.core.Anchor
import com.google.ar.core.Config
import com.google.ar.core.DepthPoint
import com.google.ar.core.Frame
import com.google.ar.core.HitResult
import com.google.ar.core.LightEstimate
import com.google.ar.core.Plane
import com.google.ar.core.Session
import com.google.ar.core.TrackingFailureReason
import com.google.ar.core.TrackingState
import com.google.ar.core.exceptions.NotTrackingException
import com.google.ar.core.exceptions.ResourceExhaustedException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

fun newArSession(context: Context): Session {
    val s = Session(context)
    val config = Config(s)
    config.depthMode =
        if (s.isDepthModeSupported(Config.DepthMode.AUTOMATIC)) Config.DepthMode.AUTOMATIC else Config.DepthMode.DISABLED
    config.planeFindingMode = Config.PlaneFindingMode.HORIZONTAL_AND_VERTICAL
    config.focusMode = Config.FocusMode.AUTO
    config.lightEstimationMode = Config.LightEstimationMode.AMBIENT_INTENSITY
    s.configure(config)
    return s
}

/** Callbacks fire on the GL thread; the receiver must hop to the UI thread. */
interface MeasureListener {
    fun onFrame(frame: OverlayFrame)
    fun onHaptic()
    fun onError(error: Throwable)
    fun onShot(bitmap: Bitmap, frame: OverlayFrame)
}

/**
 * Owns the ARCore [Session], the placed anchors and hit testing. Every member except [units] is
 * touched only on the GL thread (via GLSurfaceView.queueEvent from the UI thread).
 */
class MeasureRenderer(
    private val density: Float,
    private val newSession: () -> Session,
    private val displayRotation: () -> Int,
    private val listener: MeasureListener,
) : GLSurfaceView.Renderer {

    @Volatile var units = UnitSystem.METRIC

    private val background = BackgroundRenderer()
    private var session: Session? = null
    private var running = false
    private var geometryDirty = true
    private var width = 0
    private var height = 0

    private var chains = Chains<Anchor>()
    private var placeRequested = false
    private var shotRequested = false
    private var wasSnapped = false

    private val viewM = FloatArray(16)
    private val projM = FloatArray(16)
    private val vpM = FloatArray(16)
    private val tmpIn = FloatArray(4)
    private val tmpOut = FloatArray(4)

    // ---- commands, called on the GL thread ----

    fun start() {
        try {
            val s = session ?: newSession().also { session = it }
            s.resume()
            // Taps queued while AR was off must not fire on the first frame back.
            placeRequested = false
            shotRequested = false
            if (background.textureId != 0) s.setCameraTextureName(background.textureId)
            geometryDirty = true
            running = true
        } catch (e: Exception) {
            listener.onError(e)
        }
    }

    fun pause() {
        running = false
        try {
            session?.pause()
        } catch (_: Exception) {
            // Already paused or closed: nothing left to release.
        }
    }

    fun undo() = setChains(chains.undo())
    fun clear() = setChains(chains.clear())
    fun finish() = setChains(chains.finish())
    fun place() { placeRequested = true }
    fun shot() { shotRequested = true }

    /**
     * Called from onDestroy after the GL thread has paused for good, so nothing else touches the session. ARCore's
     * close() can take seconds, so a new thread takes sole ownership of the session and closes it off the UI thread.
     */
    fun close() {
        running = false
        val s = session
        session = null
        chains = Chains()
        if (s != null) Thread { s.close() }.start()
    }

    private fun setChains(next: Chains<Anchor>) {
        val keep = next.all.flatten().toSet()
        chains.all.flatten().toSet().filter { it !in keep }.forEach { it.detach() }
        chains = next
    }

    // ---- GLSurfaceView.Renderer ----

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.09f, 0.09f, 0.11f, 1f)
        background.createOnGlThread()
        session?.setCameraTextureName(background.textureId)
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        width = w
        height = h
        GLES20.glViewport(0, 0, w, h)
        geometryDirty = true
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        val s = session ?: return
        if (!running || width == 0) return
        if (geometryDirty) {
            s.setDisplayGeometry(displayRotation(), width, height)
            geometryDirty = false
        }
        val frame = try {
            s.update()
        } catch (e: Exception) {
            running = false
            listener.onError(e)
            return
        }
        background.draw(frame)

        val camera = frame.camera
        camera.getViewMatrix(viewM, 0)
        camera.getProjectionMatrix(projM, 0, 0.05f, 100f)
        Matrix.multiplyMM(vpM, 0, projM, 0, viewM, 0)
        val tracking = camera.trackingState == TrackingState.TRACKING

        val cx = width / 2f
        val cy = height / 2f
        val target = if (tracking) findTarget(frame, cx, cy) else null

        var placed = false
        if (placeRequested) {
            placeRequested = false
            if (target != null && chains.canPlace(target.anchor)) {
                // The surface can stop tracking between the hit test and here; then the press places nothing.
                val anchor = target.anchor ?: try {
                    target.hit!!.createAnchor()
                } catch (_: NotTrackingException) {
                    null
                } catch (_: ResourceExhaustedException) {
                    null
                }
                if (anchor != null) {
                    setChains(chains.add(anchor))
                    listener.onHaptic()
                    placed = true
                }
            }
        }
        val snapped = target?.anchor != null
        if (snapped && !wasSnapped) listener.onHaptic()
        wasSnapped = snapped || placed // the reticle sits on the new point next frame; one tick, not two

        val overlay = buildOverlay(frame, target, tracking, cx, cy)
        listener.onFrame(overlay)

        if (shotRequested) {
            shotRequested = false
            listener.onShot(readFramebuffer(), overlay)
        }
    }

    // ---- per-frame helpers ----

    private class Target(val pos: Vec3, val anchor: Anchor?, val hit: HitResult?)

    private fun findTarget(frame: Frame, cx: Float, cy: Float): Target? {
        val snapPx = SNAP_DP * density
        var best: Anchor? = null
        var bestD = snapPx
        // A PAUSED anchor's pose "may be wildly inaccurate" (ARCore docs), e.g. right after the session resumes.
        // Until the chain's last point tracks again, show coaching instead of a live length from it.
        val last = chains.active.lastOrNull()
        if (last != null && last.trackingState != TrackingState.TRACKING) return null
        for (a in chains.all.flatten().toSet()) {
            if (a.trackingState != TrackingState.TRACKING) continue
            val p = project(a.vec()) ?: continue
            val d = Math.hypot((p.x - cx).toDouble(), (p.y - cy).toDouble()).toFloat()
            if (d <= bestD) {
                bestD = d
                best = a
            }
        }
        if (best != null) return Target(best.vec(), best, null)

        val hits = frame.hitTest(cx, cy)
        val hit = hits.firstOrNull { it.trackable is DepthPoint }
            ?: hits.firstOrNull { (it.trackable as? Plane)?.isPoseInPolygon(it.hitPose) == true }
            ?: return null
        val pose = hit.hitPose
        return Target(Vec3(pose.tx(), pose.ty(), pose.tz()), null, hit)
    }

    private fun buildOverlay(frame: Frame, target: Target?, tracking: Boolean, cx: Float, cy: Float): OverlayFrame {
        val system = units
        val segments = ArrayList<OverlayFrame.Segment>()
        val totals = ArrayList<OverlayFrame.Label>()
        val dots = LinkedHashMap<Anchor, OverlayFrame.Pt?>()
        for (chain in chains.all) {
            val pts = chain.map { a -> a.vec() to project(a.vec()) }
            chain.forEachIndexed { i, a -> if (a !in dots) dots[a] = pts[i].second?.let { OverlayFrame.Pt(it.x, it.y) } }
            for (i in 1 until pts.size) {
                val (v0, p0) = pts[i - 1]
                val (v1, p1) = pts[i]
                // shortcut: a segment with an endpoint behind the camera is skipped, not clipped; clip if it flickers.
                if (p0 != null && p1 != null) {
                    segments += OverlayFrame.Segment(p0, p1, formatLength(v0.distanceTo(v1), system))
                }
            }
            val last = pts.last().second
            if (pts.size >= 3 && last != null) {
                totals += OverlayFrame.Label(last, formatLength(pathLength(pts.map { it.first }), system))
            }
        }

        var live: OverlayFrame.Segment? = null
        val lastActive = chains.active.lastOrNull()
        if (lastActive != null && target != null && target.anchor !== lastActive) {
            val from = project(lastActive.vec())
            val to = if (target.anchor != null) project(target.pos) else OverlayFrame.Pt(cx, cy)
            if (from != null && to != null) {
                live = OverlayFrame.Segment(from, to, formatLength(lastActive.vec().distanceTo(target.pos), system))
            }
        }

        val reticleAt = if (target?.anchor != null) project(target.pos) ?: OverlayFrame.Pt(cx, cy) else OverlayFrame.Pt(cx, cy)

        val camPos = frame.camera.pose.translation
        val far = target != null && target.pos.distanceTo(Vec3(camPos[0], camPos[1], camPos[2])) > LOW_ACCURACY_M
        val light = frame.lightEstimate
        val dark = light.state == LightEstimate.State.VALID && light.pixelIntensity < DARK_INTENSITY

        val coaching = when {
            !tracking -> when (frame.camera.trackingFailureReason) {
                TrackingFailureReason.INSUFFICIENT_LIGHT -> Coaching.LOW_LIGHT
                TrackingFailureReason.EXCESSIVE_MOTION -> Coaching.TOO_FAST
                TrackingFailureReason.INSUFFICIENT_FEATURES -> Coaching.NO_DETAIL
                else -> Coaching.FIND_SURFACE
            }
            // ARCore relocalises a paused anchor once the camera sees its surroundings again.
            lastActive?.trackingState == TrackingState.PAUSED -> Coaching.FIND_LAST_POINT
            target == null -> Coaching.FIND_SURFACE
            else -> null
        }

        return OverlayFrame(
            segments = segments,
            dots = dots.values.filterNotNull(),
            totals = totals,
            live = live,
            reticle = OverlayFrame.Reticle(reticleAt.x, reticleAt.y, ok = target != null, snapped = target?.anchor != null),
            coaching = coaching,
            lowAccuracy = far || dark,
            canPlace = target != null && chains.canPlace(target.anchor),
            canUndo = chains.all.isNotEmpty(),
            canClear = chains.all.isNotEmpty(),
            canFinish = chains.active.isNotEmpty(),
        )
    }

    /** World point to screen pixels, or null when behind the camera. */
    private fun project(p: Vec3): OverlayFrame.Pt? {
        tmpIn[0] = p.x; tmpIn[1] = p.y; tmpIn[2] = p.z; tmpIn[3] = 1f
        Matrix.multiplyMV(tmpOut, 0, vpM, 0, tmpIn, 0)
        val w = tmpOut[3]
        if (w <= 1e-3f) return null
        return OverlayFrame.Pt((tmpOut[0] / w + 1f) / 2f * width, (1f - tmpOut[1] / w) / 2f * height)
    }

    private fun Anchor.vec(): Vec3 = pose.let { Vec3(it.tx(), it.ty(), it.tz()) }

    private fun readFramebuffer(): Bitmap {
        val buf = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.nativeOrder())
        GLES20.glReadPixels(0, 0, width, height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buf)
        buf.rewind()
        val raw = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        raw.copyPixelsFromBuffer(buf)
        val flip = android.graphics.Matrix().apply { preScale(1f, -1f) } // GL origin is bottom-left
        return Bitmap.createBitmap(raw, 0, 0, width, height, flip, false)
    }

    private companion object {
        const val SNAP_DP = 40f
        const val LOW_ACCURACY_M = 3f
        const val DARK_INTENSITY = 0.1f
    }
}
