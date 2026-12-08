package dev.abhibansal.tapeless

import java.text.DecimalFormatSymbols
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

/** Digits and unit symbols (cm, m, in, ft) stay Latin in every language; only the decimal separator follows [locale]. */
fun formatLength(meters: Float, system: UnitSystem, locale: Locale = Locale.getDefault()): String =
    if (system == UnitSystem.METRIC) formatMetric(meters, locale) else formatImperial(meters)

private fun formatMetric(meters: Float, locale: Locale): String {
    val halfCm = (meters * 200f).roundToInt() // units of 0.5 cm
    if (halfCm < 200) {
        val whole = halfCm / 2
        return if (halfCm % 2 == 0) "$whole cm" else "$whole${decimalSeparator(locale)}5 cm"
    }
    return String.format(Locale.ROOT, "%.2f m", (meters * 100f).roundToInt() / 100f).replace('.', decimalSeparator(locale))
}

// Formatting with the locale itself would switch Arabic to Arabic-Indic digits on one path only.
fun decimalSeparator(locale: Locale = Locale.getDefault()): Char = DecimalFormatSymbols.getInstance(locale).decimalSeparator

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
