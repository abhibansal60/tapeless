package dev.abhibansal.tapeless

/**
 * Store screenshots only: a fixed measurement drawn over the live camera, because the AR emulator
 * can't track while its camera moves. Debug builds start it with `am start ... --ez demo true`;
 * MainActivity checks BuildConfig.DEBUG, so R8 strips this from release.
 */
fun demoFrame(w: Int, h: Int, system: UnitSystem): OverlayFrame {
    fun p(x: Float, y: Float) = OverlayFrame.Pt(w * x, h * y)
    val a = p(0.10f, 0.62f)
    val b = p(0.86f, 0.44f)
    val c = p(0.60f, 0.30f)
    return OverlayFrame(
        segments = listOf(
            OverlayFrame.Segment(a, b, formatLength(1.62f, system)),
            OverlayFrame.Segment(b, c, formatLength(0.945f, system)),
        ),
        dots = listOf(a, b, c),
        totals = listOf(OverlayFrame.Label(c, formatLength(2.565f, system))),
        reticle = OverlayFrame.Reticle(c.x, c.y, ok = true, snapped = true),
        coaching = null,
        canPlace = true, canUndo = true, canClear = true, canFinish = true,
    )
}
