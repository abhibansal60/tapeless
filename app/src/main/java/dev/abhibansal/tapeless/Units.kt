package dev.abhibansal.tapeless

import java.util.Locale
import kotlin.math.roundToInt

enum class UnitSystem {
    METRIC, IMPERIAL;

    companion object {
        fun forCountry(iso: String): UnitSystem =
            if (iso.uppercase(Locale.ROOT) in setOf("US", "LR", "MM")) IMPERIAL else METRIC
    }
}

private const val METERS_PER_INCH = 0.0254f

// shortcut: Locale.ROOT decimal point; localise when the UI gets translations.
fun formatLength(meters: Float, system: UnitSystem): String =
    if (system == UnitSystem.METRIC) formatMetric(meters) else formatImperial(meters)

private fun formatMetric(meters: Float): String {
    val halfCm = (meters * 200f).roundToInt() // units of 0.5 cm
    if (halfCm < 200) {
        val whole = halfCm / 2
        return if (halfCm % 2 == 0) "$whole cm" else "$whole.5 cm"
    }
    return String.format(Locale.ROOT, "%.2f m", (meters * 100f).roundToInt() / 100f)
}

private fun formatImperial(meters: Float): String {
    val inches = meters / METERS_PER_INCH
    val quarters = (inches * 4f).roundToInt()
    if (quarters < 36 * 4) {
        val whole = quarters / 4
        val frac = listOf("", "¼", "½", "¾")[quarters % 4]
        return if (whole == 0 && frac.isNotEmpty()) "$frac in" else "$whole$frac in"
    }
    val total = inches.roundToInt()
    val ft = total / 12
    val rest = total % 12
    return if (rest == 0) "$ft ft" else "$ft ft $rest in"
}
