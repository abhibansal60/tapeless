package dev.abhibansal.tapeless

/** Everything the UI thread needs to draw one frame. Built on the GL thread, immutable, screen-space pixels. */
data class OverlayFrame(
    val segments: List<Segment> = emptyList(),
    val dots: List<Pt> = emptyList(),
    val totals: List<Label> = emptyList(),
    val live: Segment? = null,
    val reticle: Reticle = Reticle(0f, 0f, ok = false, snapped = false),
    val coaching: Coaching? = Coaching.FIND_SURFACE,
    val lowAccuracy: Boolean = false,
    val canPlace: Boolean = false,
    val canUndo: Boolean = false,
    val canClear: Boolean = false,
    val canFinish: Boolean = false,
    /** A point was placed this frame; [placedLength] is the segment it completed, null for a chain's first point. */
    val placed: Boolean = false,
    val placedLength: String? = null,
    val units: UnitSystem = UnitSystem.METRIC,
    /** Point indices can swap while the number of visible segments stays the same. */
    val hiddenPoints: List<Int> = emptyList(),
) {
    /** In a photo the reticle marks the live endpoint, otherwise it is just an aiming aid. */
    val photoReticle: Reticle? get() = reticle.takeIf { live != null }

    /** Every drawn length for TalkBack, totals worded by [total] ("Total %1$s"); null when nothing is measured. */
    fun spokenLengths(total: (String) -> String): String? =
        (segments.map { it.label } + totals.map { total(it.text) }).joinToString(", ").ifEmpty { null }

    /** Changes when the measurement does (a length added, removed or coming into view, new units), not when ARCore
     *  nudges a length across a rounding step. */
    data class Measurement(val segments: Int, val totals: Int, val units: UnitSystem, val hiddenPoints: List<Int>)
    val measurement = Measurement(segments.size, totals.size, units, hiddenPoints)

    data class Pt(val x: Float, val y: Float)
    /** [at] is where the length label goes: the middle, or the middle of the part on screen. */
    data class Segment(val a: Pt, val b: Pt, val label: String, val at: Pt = Pt((a.x + b.x) / 2, (a.y + b.y) / 2))
    data class Label(val at: Pt, val text: String)
    data class Reticle(val x: Float, val y: Float, val ok: Boolean, val snapped: Boolean)
}

enum class Coaching { FIND_SURFACE, LOW_LIGHT, TOO_FAST, NO_DETAIL, FIND_LAST_POINT, FIND_POINTS, POINT_LOST, OLDER_POINT_LOST }
