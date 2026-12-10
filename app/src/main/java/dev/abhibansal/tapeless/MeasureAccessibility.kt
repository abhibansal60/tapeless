package dev.abhibansal.tapeless

import android.text.TextUtils
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat

/** Exposes Measure's canvas labels and placement feedback to TalkBack. */
internal class MeasureAccessibility(
    private val overlay: View,
    private val placeButton: View,
    coaching: View,
    accuracy: View,
    place: () -> Unit,
) {
    private val context = overlay.context
    private var describedMeasurement: Triple<Int, Int, UnitSystem>? = null

    init {
        // TalkBack's double-tap on the camera view lands at its centre, the reticle, and places a point; say so.
        ViewCompat.replaceAccessibilityAction(
            overlay, AccessibilityActionCompat.ACTION_CLICK, context.getString(R.string.place_point),
        ) { _, _ ->
            place()
            true
        }

        // Dispatch the pill's TalkBack hover event without sending the same touch to the overlay beneath it.
        val holdPillHover = View.OnHoverListener { view, event ->
            view.onHoverEvent(event)
            true
        }
        coaching.setOnHoverListener(holdPillHover)
        accuracy.setOnHoverListener(holdPillHover)
    }

    /**
     * Lengths are canvas text. TalkBack reads them from the overlay's description when it is touched, and re-reads a
     * focused view's description on every change, so while focused it is refreshed only when the measurement changes.
     * Each placement is spoken once: by that re-read when the focused overlay's description changes, else announced.
     */
    fun describeLengths(frame: OverlayFrame) {
        val focused = overlay.isAccessibilityFocused
        val measurement = frame.measurement
        var reread = false
        if (measurement != describedMeasurement || !focused) {
            describedMeasurement = measurement
            // The place action makes the overlay a TalkBack stop, so it needs a name when nothing is drawn.
            val description = frame.spokenLengths { context.getString(R.string.total, it) }
                ?: context.getString(R.string.tab_measure)
            reread = focused && !TextUtils.equals(overlay.contentDescription, description)
            overlay.contentDescription = description
        }
        if (frame.placed && !reread) announce(frame.placedLength ?: context.getString(R.string.point_placed))
    }

    // From the + button, which is clickable and so always important for accessibility; TalkBack drops events from
    // views that are not. No view holds this text to make a live region of.
    @Suppress("DEPRECATION")
    fun announce(text: CharSequence) = placeButton.announceForAccessibility(text)
}
