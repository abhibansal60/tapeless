package dev.abhibansal.tapeless

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.TypedValue
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat

/** Draws the measurement lines, labels and reticle from the latest [OverlayFrame]. UI thread only. */
class OverlayView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    /** Null until the first AR frame, so nothing (not even a default reticle at 0, 0) draws before it. */
    private var frame: OverlayFrame? = null

    /** + tapped near the reticle. */
    var onPlaceTap: (() -> Unit)? = null

    /** Long press on a length label. */
    var onCopyLabel: ((String) -> Unit)? = null

    /** Lines, labels and the snapped reticle; also burned into saved photos. */
    var lineColor = LineColor.WHITE
        set(value) {
            field = value
            invalidate()
        }

    private val dp = resources.displayMetrics.density
    private val ink = ContextCompat.getColor(context, R.color.ink)

    private val outline = stroke(ink, 7f).apply { alpha = 200 }
    private val line = stroke(0, 3.5f)
    private val liveOutline = stroke(ink, 7f).apply { alpha = 150; pathEffect = DashPathEffect(floatArrayOf(18 * dp, 10 * dp), 0f) }
    private val liveLine = stroke(0, 3.5f).apply { pathEffect = DashPathEffect(floatArrayOf(18 * dp, 10 * dp), 0f) }
    private val dotFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
    private val dotRing = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; alpha = 200 }
    private val pill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pillEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; alpha = 200 }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        // sp, so the labels follow the system font size like the rest of the UI; the pill grows with them.
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 14f, resources.displayMetrics)
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    private val ringOutline = stroke(ink, 2f).apply { alpha = 200 }
    private val ring = stroke(0xFFFFFFFF.toInt(), 2.5f)
    private val reticleDot = Paint(Paint.ANTI_ALIAS_FLAG)

    private val labelHits = ArrayList<Pair<RectF, String>>()
    private val rect = RectF()

    private val gestures = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true

        override fun onSingleTapUp(e: MotionEvent): Boolean {
            val d = Math.hypot((e.x - width / 2f).toDouble(), (e.y - height / 2f).toDouble())
            if (d <= TAP_DP * dp) {
                performClick()
                onPlaceTap?.invoke()
            }
            return true
        }

        override fun onLongPress(e: MotionEvent) {
            val hit = synchronized(labelHits) { labelHits.firstOrNull { it.first.contains(e.x, e.y) } } ?: return
            onCopyLabel?.invoke(hit.second)
        }
    })

    /** Safe from any thread. */
    fun submit(f: OverlayFrame?) {
        synchronized(labelHits) {
            // A long press can arrive before the next draw removes a lost measurement.
            if (f == null || frame?.measurement != f.measurement) labelHits.clear()
            frame = f
        }
        postInvalidate()
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun onTouchEvent(event: MotionEvent): Boolean = gestures.onTouchEvent(event)

    override fun onDraw(canvas: Canvas) {
        synchronized(labelHits) {
            val f = frame ?: return
            labelHits.clear()
            drawScene(canvas, f, labelHits)
            drawReticle(canvas, f.reticle)
        }
    }

    fun drawPhoto(canvas: Canvas, f: OverlayFrame) {
        drawScene(canvas, f)
        f.photoReticle?.let { drawReticle(canvas, it) }
    }

    private fun drawScene(canvas: Canvas, f: OverlayFrame, hits: MutableList<Pair<RectF, String>>? = null) {
        line.color = lineColor.argb
        liveLine.color = lineColor.argb
        pill.color = lineColor.argb
        text.color = lineColor.labelText
        f.live?.let {
            canvas.drawLine(it.a.x, it.a.y, it.b.x, it.b.y, liveOutline)
            canvas.drawLine(it.a.x, it.a.y, it.b.x, it.b.y, liveLine)
        }
        for (s in f.segments) canvas.drawLine(s.a.x, s.a.y, s.b.x, s.b.y, outline)
        for (s in f.segments) canvas.drawLine(s.a.x, s.a.y, s.b.x, s.b.y, line)
        for (d in f.dots) {
            canvas.drawCircle(d.x, d.y, 7 * dp, dotRing)
            canvas.drawCircle(d.x, d.y, 5 * dp, dotFill)
        }
        f.live?.let { drawLabel(canvas, it.at.x, it.at.y, it.label, null) }
        for (s in f.segments) drawLabel(canvas, s.at.x, s.at.y, s.label, hits)
        // The pill's bottom edge 35 dp up clears the 30 dp snapped reticle, which sits on the last point after each place.
        val totalUp = 35 * dp + pillHeight() / 2
        for (t in f.totals) drawLabel(canvas, t.at.x, t.at.y - totalUp, context.getString(R.string.total, t.text), hits, t.text)
    }

    private fun drawLabel(c: Canvas, x: Float, y: Float, label: String, hits: MutableList<Pair<RectF, String>>?, copy: String = label) {
        val w = text.measureText(label) + 20 * dp
        val h = pillHeight()
        rect.set(x - w / 2, y - h / 2, x + w / 2, y + h / 2)
        c.drawRoundRect(rect.left - 1.5f * dp, rect.top - 1.5f * dp, rect.right + 1.5f * dp, rect.bottom + 1.5f * dp, h / 2, h / 2, pillEdge)
        c.drawRoundRect(rect, h / 2, h / 2, pill)
        c.drawText(label, x, y - (text.ascent() + text.descent()) / 2, text)
        hits?.add(RectF(rect) to copy)
    }

    private fun pillHeight() = text.textSize + 12 * dp

    private fun drawReticle(c: Canvas, r: OverlayFrame.Reticle) {
        val color = when {
            r.snapped -> lineColor.argb
            r.ok -> 0xFFFFFFFF.toInt()
            else -> 0xFF9AA0A6.toInt()
        }
        ring.color = color
        reticleDot.color = color
        val radius = (if (r.snapped) 30 else 22) * dp
        c.drawCircle(r.x, r.y, radius + 1.5f * dp, ringOutline)
        c.drawCircle(r.x, r.y, radius, ring)
        c.drawCircle(r.x, r.y, 3.5f * dp, reticleDot)
    }

    private fun stroke(color: Int, widthDp: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = widthDp * dp
        strokeCap = Paint.Cap.ROUND
    }

    private companion object {
        const val TAP_DP = 80f
    }
}
