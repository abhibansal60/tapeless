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
) {
    data class Pt(val x: Float, val y: Float)
    /** [at] is where the length label goes: the middle, or the middle of the part on screen. */
    data class Segment(val a: Pt, val b: Pt, val label: String, val at: Pt = Pt((a.x + b.x) / 2, (a.y + b.y) / 2))
    data class Label(val at: Pt, val text: String)
    data class Reticle(val x: Float, val y: Float, val ok: Boolean, val snapped: Boolean)
}

enum class Coaching { FIND_SURFACE, LOW_LIGHT, TOO_FAST, NO_DETAIL, FIND_LAST_POINT }
