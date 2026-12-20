package dev.abhibansal.tapeless

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat

/** Spirit level driven by the gravity sensor only. Call [start] and [stop] with visibility. */
class LevelView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs), SensorEventListener {

    private val sensors = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val gravitySensor = sensors.getDefaultSensor(Sensor.TYPE_GRAVITY)
    private val accelSensor = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val g = FloatArray(3)
    private var haveG = false
    private var zero: LevelReading? = null
    private var raw: LevelReading = LevelReading.Flat(0f, 0f)
    private val spoken = Throttle(SPOKEN_GAP_MS)

    private val dp = resources.displayMetrics.density
    private val ok = ContextCompat.getColor(context, R.color.level_ok)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val big = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }

    // sp, so the readings and hint follow the system font size.
    private val flatText = sp(28f)
    private val edgeText = sp(48f)
    private val hintPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = sp(14f)
        color = 0xFFB0B4BA.toInt()
    }
    private var hintLayout: StaticLayout? = null

    init {
        setBackgroundColor(ContextCompat.getColor(context, R.color.ink))
        setOnClickListener {
            // A zero from the other mode does not apply here, so a tap takes a new one instead of clearing it.
            zero = if (raw.isZeroedBy(zero)) null else raw
            describe(hintChanged = true)
            layoutHint()
            invalidate()
        }
        describe(hintChanged = true)
    }

    /**
     * The reading is canvas text. TalkBack reads the tap hint as the label and the reading as the state, and speaks
     * every state change while the level has focus, so the reading updates at most once a second, not at sensor rate.
     */
    private fun describe(hintChanged: Boolean = false) {
        if (hintChanged) contentDescription = context.getString(hint())
        if (hintChanged || spoken.allow(SystemClock.uptimeMillis())) ViewCompat.setStateDescription(this, raw.relativeTo(zero).text())
    }

    private fun hint() = if (raw.isZeroedBy(zero)) R.string.level_tap_clear else R.string.level_tap_zero

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w != oldw) layoutHint()
    }

    private fun layoutHint() {
        val text = context.getString(hint())
        val availableWidth = (width - 32 * dp).toInt()
        hintLayout = if (availableWidth > 0) {
            StaticLayout.Builder.obtain(text, 0, text.length, hintPaint, availableWidth)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .build()
        } else {
            null
        }
    }

    fun start() {
        val sensor = gravitySensor ?: accelSensor ?: return
        haveG = false
        sensors.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
    }

    fun stop() = sensors.unregisterListener(this)

    override fun onSensorChanged(e: SensorEvent) {
        if (!haveG) {
            for (i in 0..2) g[i] = e.values[i]
            haveG = true
        } else {
            for (i in 0..2) g[i] += ALPHA * (e.values[i] - g[i]) // low-pass
        }
        val (sx, sy) = toScreenAxes(g[0], g[1], display?.rotation ?: 0)
        val wasZeroed = raw.isZeroedBy(zero)
        raw = readLevel(sx, sy, g[2])
        val modeChanged = raw.isZeroedBy(zero) != wasZeroed
        if (modeChanged) layoutHint()
        describe(hintChanged = modeChanged)
        invalidate()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onDraw(canvas: Canvas) {
        val shown = raw.relativeTo(zero)
        val color = if (shown.isLevel()) ok else 0xFFFFFFFF.toInt()
        paint.color = color
        paint.strokeWidth = 3 * dp
        fill.color = color
        big.color = color
        val cx = width / 2f
        val cy = height / 2f
        val r = minOf(width, height) * 0.36f

        when (shown) {
            is LevelReading.Flat -> {
                canvas.drawCircle(cx, cy, r, paint)
                canvas.drawLine(cx - r, cy, cx + r, cy, paint.apply { strokeWidth = 1 * dp })
                canvas.drawLine(cx, cy - r, cx, cy + r, paint)
                paint.strokeWidth = 3 * dp
                // 10 degrees pushes the bubble to the ring; the bubble rises toward the high side.
                val k = r / 10f
                val bx = (shown.x * k).coerceIn(-r, r)
                val by = (shown.y * k).coerceIn(-r, r)
                canvas.drawCircle(cx + bx, cy - by, 22 * dp, fill)
            }
            is LevelReading.Edge -> {
                canvas.save()
                canvas.rotate(shown.angle, cx, cy)
                paint.strokeWidth = 5 * dp
                canvas.drawLine(cx - r * 1.4f, cy, cx + r * 1.4f, cy, paint)
                canvas.restore()
                paint.strokeWidth = 1 * dp
                paint.alpha = 90
                canvas.drawLine(cx - r * 1.4f, cy, cx + r * 1.4f, cy, paint)
            }
        }
        val hint = hintLayout
        val hintTop = hint?.let { height - 32 * dp - it.getLineBaseline(it.lineCount - 1) } ?: height.toFloat()
        big.textSize = if (shown is LevelReading.Flat) flatText else edgeText
        val readingY = minOf(cy + r + 72 * dp, hintTop - 8 * dp - big.descent())
        canvas.drawText(shown.text(), cx, readingY, big)
        if (hint != null) {
            canvas.save()
            canvas.translate((width - hint.width) / 2f, hintTop)
            hint.draw(canvas)
            canvas.restore()
        }
    }

    private fun sp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, resources.displayMetrics)

    private companion object {
        const val ALPHA = 0.15f
        const val SPOKEN_GAP_MS = 1000L
    }
}
