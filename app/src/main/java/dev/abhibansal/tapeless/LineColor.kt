package dev.abhibansal.tapeless

import androidx.annotation.StringRes

private const val WHITE_TEXT = 0xFFFFFFFF.toInt()
private const val INK_TEXT = 0xFF16181D.toInt() // R.color.ink

/**
 * Colours for lines, labels and the snapped reticle. Over the dark outline each one shows on light surfaces, and
 * each one but the brand pink is bright enough to show on dark wood and floors where the outline disappears.
 */
enum class LineColor(val argb: Int, val labelText: Int, @StringRes val label: Int) {
    PINK(0xFFFF2D87.toInt(), WHITE_TEXT, R.string.color_pink), // R.color.brand
    GREEN(0xFF8BFF3C.toInt(), INK_TEXT, R.string.color_green),
    BLUE(0xFF2CD8FF.toInt(), INK_TEXT, R.string.color_blue),
    ORANGE(0xFFFF8A1F.toInt(), INK_TEXT, R.string.color_orange),
    WHITE(0xFFFFFFFF.toInt(), INK_TEXT, R.string.color_white);

    companion object {
        /** A missing or unknown saved name falls back to white, the plainest on a camera image. */
        fun fromPref(name: String?): LineColor = entries.firstOrNull { it.name == name } ?: WHITE
    }
}
