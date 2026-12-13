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
import com.google.ar.core.Point
import com.google.ar.core.Session
import com.google.ar.core.TrackingFailureReason
import com.google.ar.core.TrackingState
import com.google.ar.core.exceptions.DeadlineExceededException
import com.google.ar.core.exceptions.NotTrackingException
import com.google.ar.core.exceptions.ResourceExhaustedException
import java.nio.ByteBuffer
import kotlin.math.abs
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

/** Light to strong: the reticle found a surface, it snapped onto a point, a point was placed. */
enum class Haptic { SURFACE, SNAP, PLACE }

/** Callbacks fire on the GL thread; the receiver must hop to the UI thread. */
interface MeasureListener {
    fun onFrame(frame: OverlayFrame)
    fun onHaptic(kind: Haptic)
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
    private var hadTarget = false
    private var held: Target? = null
    private var missed = 0

    private val viewM = FloatArray(16)
    private val projM = FloatArray(16)
    private val vpM = FloatArray(16)
    private val tmpIn = FloatArray(4)
    private val clipA = FloatArray(4)
    private val clipB = FloatArray(4)

    // ---- commands, called on the GL thread ----

    fun start() {
        try {
            val s = session ?: newSession().also { session = it }
            s.resume()
            // Taps queued while AR was off must not fire on the first frame back.
            placeRequested = false
            shotRequested = false
            held = null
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
    fun place() {
        // Give a late tap the full wait for a fresh hit. Extra taps must not extend it.
        if (placeRequested) return
        placeRequested = true
        missed = 0
    }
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
        held = null // it may point at an anchor about to be detached
        placeRequested = false // a press waiting through a hold must not land after undo, clear or finish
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
        camera.getProjectionMatrix(projM, 0, NEAR_M, 100f)
        Matrix.multiplyMM(vpM, 0, projM, 0, viewM, 0)
        val tracking = camera.trackingState == TrackingState.TRACKING

        val cx = width / 2f
        val cy = height / 2f
        // A PAUSED anchor's pose "may be wildly inaccurate" (ARCore docs), e.g. right after the session resumes.
        // Until the chain's last point tracks again, show coaching instead of a live length from it.
        val lastPaused = chains.active.lastOrNull()?.let { it.trackingState != TrackingState.TRACKING } == true
        val found = if (tracking && !lastPaused) findTarget(frame, cx, cy) else null
        // Shiny or plain surfaces such as tiles drop hits for a frame or two; holding the last one stops + and the
        // reticle from flickering off while the phone moves. A held snap whose point stopped tracking is never reused.
        val previous = held?.takeIf { it.anchor == null || it.anchor.tracks }
        val target = when {
            found != null -> found.also { held = it; missed = 0 }
            // A hit from an older frame can't make an anchor (DeadlineExceededException), so a held target has no
            // hit: + stays on, and a press waits for the next real hit.
            tracking && !lastPaused && previous != null && ++missed <= HOLD_FRAMES -> Target(previous.pos, previous.anchor, null)
            else -> null.also { held = null }
        }

        var placed = false
        val waiting = target != null && target.anchor == null && target.hit == null
        if (placeRequested && !waiting) {
            placeRequested = false
            if (target != null && chains.canPlace(target.anchor)) {
                // The surface can stop tracking between the hit test and here; then the press places nothing.
                val anchor = target.anchor ?: try {
                    target.hit!!.createAnchor()
                } catch (_: NotTrackingException) {
                    null
                } catch (_: ResourceExhaustedException) {
                    null
                } catch (_: DeadlineExceededException) {
                    null
                }
                if (anchor != null) {
                    setChains(chains.add(anchor))
                    listener.onHaptic(Haptic.PLACE)
                    placed = true
                }
            }
        }
        val snapped = target?.anchor != null
        if (!placed) {
            if (snapped && !wasSnapped) listener.onHaptic(Haptic.SNAP)
            else if (target != null && !hadTarget) listener.onHaptic(Haptic.SURFACE)
        }
        wasSnapped = snapped || placed // the reticle sits on the new point next frame; one tick, not two
        hadTarget = target != null

        val overlay = buildOverlay(frame, target, tracking, cx, cy, placed)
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

        // Hits come nearest first. Take any surface ARCore trusts, then a known plane beyond its detected outline,
        // so the far corner of a tile still counts.
        val hits = frame.hitTest(cx, cy)
        val hit = hits.firstOrNull { h ->
            when (val t = h.trackable) {
                is Plane -> t.isPoseInPolygon(h.hitPose)
                is DepthPoint -> true
                is Point -> t.orientationMode == Point.OrientationMode.ESTIMATED_SURFACE_NORMAL
                else -> false
            }
        }
            ?: hits.firstOrNull { h -> (h.trackable as? Plane)?.let { nearOutline(it, h.hitPose) } == true }
            ?: return null
        val pose = hit.hitPose
        return Target(Vec3(pose.tx(), pose.ty(), pose.tz()), null, hit)
    }

    /** A plane's hit is trusted a little past the outline found so far, not across the room. */
    private fun nearOutline(p: Plane, at: com.google.ar.core.Pose): Boolean {
        if (p.trackingState != TrackingState.TRACKING || p.subsumedBy != null) return false
        // In the plane's own frame its extents lie along X and Z, so check each side, not a circle.
        val local = p.centerPose.inverse().transformPoint(floatArrayOf(at.tx(), at.ty(), at.tz()))
        return abs(local[0]) <= p.extentX / 2 + OUTLINE_MARGIN_M && abs(local[2]) <= p.extentZ / 2 + OUTLINE_MARGIN_M
    }

    private fun buildOverlay(frame: Frame, target: Target?, tracking: Boolean, cx: Float, cy: Float, placed: Boolean): OverlayFrame {
        val system = units
        val segments = ArrayList<OverlayFrame.Segment>()
        val totals = ArrayList<OverlayFrame.Label>()
        val dots = LinkedHashMap<Anchor, OverlayFrame.Pt?>()
        // Never read an unreliable pose. Keep the chain so the same points return after relocalisation.
        val hidden = ArrayList<Int>()
        var stopped = false
        var index = 0
        for (chain in if (tracking) chains.all else emptyList()) {
            val pts = chain.map { anchor ->
                val id = index++
                val state = anchor.trackingState
                if (state == TrackingState.TRACKING) {
                    anchor.vec().also { if (anchor !in dots) dots[anchor] = project(it) }
                } else {
                    hidden += id
                    if (state == TrackingState.STOPPED) stopped = true
                    null
                }
            }
            for (i in 1 until pts.size) {
                val a = pts[i - 1] ?: continue
                val b = pts[i] ?: continue
                segment(a, b, system)?.let { segments += it }
            }
            val last = dots[chain.last()]
            if (pts.size >= 3 && last != null && null !in pts) {
                totals += OverlayFrame.Label(last, formatLength(pathLength(pts.requireNoNulls()), system))
            }
        }

        val lastActive = chains.active.lastOrNull()
        val live = if (lastActive != null && target != null && target.anchor !== lastActive) {
            segment(lastActive.vec(), target.pos, system)
        } else {
            null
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
            lastActive?.trackingState == TrackingState.STOPPED -> Coaching.POINT_LOST
            // Undo would remove newer, valid points first. Keep surface guidance available.
            stopped && target == null -> Coaching.FIND_SURFACE
            stopped -> Coaching.OLDER_POINT_LOST
            hidden.isNotEmpty() -> Coaching.FIND_POINTS
            target == null -> Coaching.FIND_SURFACE
            else -> null
        }

        return OverlayFrame(
            segments = segments,
            hiddenPoints = hidden,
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
            placed = placed,
            units = system,
            placedLength = if (placed && chains.active.size >= 2) {
                val (a, b) = chains.active.takeLast(2)
                formatLength(a.vec().distanceTo(b.vec()), system)
            } else {
                null
            },
        )
    }

    /** World point to screen pixels, or null when behind the camera's near plane. */
    private fun project(p: Vec3): OverlayFrame.Pt? {
        toClip(p, clipA)
        return if (clipA[3] < NEAR_M) null else toScreen(clipA)
    }

    /**
     * World segment to screen pixels, labelled with its length. A segment that crosses the near plane keeps the part in
     * front of the camera, so measuring a room still shows the line and length after walking past its first point.
     * Null when the whole segment is behind the camera.
     */
    private fun segment(p: Vec3, q: Vec3, system: UnitSystem): OverlayFrame.Segment? {
        toClip(p, clipA)
        toClip(q, clipB)
        val wa = clipA[3]
        val wb = clipB[3]
        if (wa < NEAR_M && wb < NEAR_M) return null
        // In clip space w is the depth in front of the camera, and it varies linearly along the segment.
        if (wa < NEAR_M) moveToward(clipA, clipB, (NEAR_M - wa) / (wb - wa))
        if (wb < NEAR_M) moveToward(clipB, clipA, (NEAR_M - wb) / (wa - wb))
        val a = toScreen(clipA)
        val b = toScreen(clipB)
        return OverlayFrame.Segment(a, b, formatLength(p.distanceTo(q), system), visibleMiddle(a, b))
    }

    private fun toClip(p: Vec3, out: FloatArray) {
        tmpIn[0] = p.x; tmpIn[1] = p.y; tmpIn[2] = p.z; tmpIn[3] = 1f
        Matrix.multiplyMV(out, 0, vpM, 0, tmpIn, 0)
    }

    private fun toScreen(c: FloatArray) = OverlayFrame.Pt((c[0] / c[3] + 1f) / 2f * width, (1f - c[1] / c[3]) / 2f * height)

    private fun moveToward(c: FloatArray, other: FloatArray, t: Float) {
        for (i in 0..3) c[i] += t * (other[i] - c[i])
    }

    /** Middle of the part of a→b inside the screen (Liang–Barsky), so a label stays readable when one end is off it. */
    private fun visibleMiddle(a: OverlayFrame.Pt, b: OverlayFrame.Pt): OverlayFrame.Pt {
        val dx = b.x - a.x
        val dy = b.y - a.y
        var t0 = 0f
        var t1 = 1f
        // Each screen edge as p * t <= q.
        fun edge(p: Float, q: Float) {
            if (p == 0f) {
                if (q < 0f) t1 = -1f // parallel to this edge and outside it
            } else if (p < 0f) {
                t0 = maxOf(t0, q / p)
            } else {
                t1 = minOf(t1, q / p)
            }
        }
        edge(-dx, a.x)
        edge(dx, width - a.x)
        edge(-dy, a.y)
        edge(dy, height - a.y)
        val t = if (t0 <= t1) (t0 + t1) / 2f else 0.5f // wholly off screen: the label is too, wherever it goes
        return OverlayFrame.Pt(a.x + t * dx, a.y + t * dy)
    }

    private val Anchor.tracks get() = trackingState == TrackingState.TRACKING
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
        const val NEAR_M = 0.05f
        const val HOLD_FRAMES = 15 // about half a second at 30 fps
        const val OUTLINE_MARGIN_M = 0.5f
        const val LOW_ACCURACY_M = 3f
        const val DARK_INTENSITY = 0.1f
    }
}
