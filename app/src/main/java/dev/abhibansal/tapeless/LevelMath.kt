package dev.abhibansal.tapeless

import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sqrt

sealed interface LevelReading {
    /** Phone lying flat: tilt in degrees along each axis (bubble mode). */
    data class Flat(val x: Float, val y: Float) : LevelReading

    /** Phone on an edge: degrees from the nearest multiple of 90. */
    data class Edge(val angle: Float) : LevelReading
}

private val FLAT_COS = cos(Math.toRadians(45.0)).toFloat()
private const val LEVEL_TOLERANCE = 0.2f

/** Input is the gravity vector in device axes; an upright portrait phone reads y of about +9.8. */
fun readLevel(gx: Float, gy: Float, gz: Float): LevelReading {
    val g = sqrt(gx * gx + gy * gy + gz * gz)
    if (g == 0f) return LevelReading.Flat(0f, 0f) // free fall: no direction to read
    if (abs(gz) / g > FLAT_COS) {
        val az = abs(gz)
        return LevelReading.Flat(deg(atan2(gx, az)), deg(atan2(gy, az)))
    }
    return LevelReading.Edge(wrap90(deg(atan2(gx, gy))))
}

fun LevelReading.relativeTo(zero: LevelReading?): LevelReading = when {
    this is LevelReading.Flat && zero is LevelReading.Flat -> LevelReading.Flat(x - zero.x, y - zero.y)
    this is LevelReading.Edge && zero is LevelReading.Edge -> LevelReading.Edge(wrap90(angle - zero.angle))
    else -> this
}

/** A zero only applies in the mode it was taken in (flat or edge), as in [relativeTo]. */
fun LevelReading.isZeroedBy(zero: LevelReading?): Boolean = zero != null && zero::class == this::class

/** The zero to keep after a new reading: switching between flat and edge clears it. */
fun LevelReading.keptZero(zero: LevelReading?): LevelReading? = if (isZeroedBy(zero)) zero else null

/** A tap clears a zero that applies to this reading; otherwise it zeroes against the current surface. */
fun LevelReading.tapZero(zero: LevelReading?): LevelReading? = if (isZeroedBy(zero)) null else this

fun LevelReading.isLevel(): Boolean = when (this) {
    is LevelReading.Flat -> abs(x) <= LEVEL_TOLERANCE && abs(y) <= LEVEL_TOLERANCE
    is LevelReading.Edge -> abs(angle) <= LEVEL_TOLERANCE
}

/** The reading as the level shows it: "X 0.3°   Y -1.2°" lying flat, "2.4°" on an edge. */
fun LevelReading.text(locale: Locale = Locale.getDefault()): String = when (this) {
    is LevelReading.Flat -> "X ${degrees(x, locale)}   Y ${degrees(y, locale)}"
    is LevelReading.Edge -> degrees(angle, locale)
}

// Adding 0f turns a rounded -0.0 into 0.0, so a level surface never reads "-0.0°".
private fun degrees(v: Float, locale: Locale) =
    String.format(Locale.ROOT, "%.1f°", Math.round(v * 10) / 10f + 0f).replace('.', decimalSeparator(locale))

private fun deg(rad: Float) = Math.toDegrees(rad.toDouble()).toFloat()

private fun wrap90(a: Float) = a - (a / 90f).roundToInt() * 90f

/**
 * Gravity x/y in the screen's axes. [quarterTurns] is Display.getRotation() (0..3): portrait-locked Tapeless
 * still runs rotated on tablets whose natural orientation is landscape, where device x is not screen x.
 */
fun toScreenAxes(gx: Float, gy: Float, quarterTurns: Int): Pair<Float, Float> = when (quarterTurns and 3) {
    1 -> -gy to gx
    2 -> -gx to -gy
    3 -> gy to -gx
    else -> gx to gy
}
