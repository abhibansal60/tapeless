package dev.abhibansal.tapeless

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class UnitsTest {
    private fun m(v: Float) = formatLength(v, UnitSystem.METRIC, Locale.ROOT)
    private fun i(v: Float) = formatLength(v, UnitSystem.IMPERIAL)

    @Test fun countries() {
        assertEquals(UnitSystem.IMPERIAL, UnitSystem.forCountry("US"))
        assertEquals(UnitSystem.IMPERIAL, UnitSystem.forCountry("lr"))
        assertEquals(UnitSystem.IMPERIAL, UnitSystem.forCountry("MM"))
        assertEquals(UnitSystem.METRIC, UnitSystem.forCountry("IN"))
        assertEquals(UnitSystem.METRIC, UnitSystem.forCountry(""))
    }

    @Test fun metricUnderOneMeterRoundsToHalfCm() {
        assertEquals("42 cm", m(0.42f))
        assertEquals("42.5 cm", m(0.4251f))
        assertEquals("42.5 cm", m(0.4274f))
        assertEquals("43 cm", m(0.4280f))
        assertEquals("0 cm", m(0f))
    }

    @Test fun metricOverOneMeterUsesMetersToWholeCm() {
        assertEquals("1.23 m", m(1.234f))
        assertEquals("1.00 m", m(1f))
        assertEquals("2.50 m", m(2.5f))
    }

    @Test fun metricRoundingUpPastOneMeterSwitchesUnit() {
        assertEquals("1.00 m", m(0.9990f))
    }

    @Test fun imperialUnder36InchesUsesQuarters() {
        assertEquals("16¼ in", i(16.25f * 0.0254f))
        assertEquals("3 in", i(3f * 0.0254f))
        assertEquals("3½ in", i(3.5f * 0.0254f))
        assertEquals("3¾ in", i(3.7f * 0.0254f))
        assertEquals("¼ in", i(0.25f * 0.0254f))
        assertEquals("0 in", i(0f))
    }

    @Test fun imperialOver36InchesUsesFeetAndWholeInches() {
        assertEquals("5 ft 3 in", i(63f * 0.0254f))
        assertEquals("5 ft", i(60f * 0.0254f))
        assertEquals("3 ft", i(36f * 0.0254f))
        assertEquals("3 ft 1 in", i(36.6f * 0.0254f))
    }

    @Test fun decimalSeparatorFollowsLocale() {
        assertEquals("42,5 cm", formatLength(0.425f, UnitSystem.METRIC, Locale.GERMANY))
        assertEquals("1,23 m", formatLength(1.23f, UnitSystem.METRIC, Locale.GERMANY))
    }

    @Test fun digitsStayLatinInArabic() {
        val ar = Locale.forLanguageTag("ar")
        for (len in listOf(0.425f, 1.23f)) {
            val s = formatLength(len, UnitSystem.METRIC, ar)
            assertEquals(s, "", s.filter { it in '\u0660'..'\u0669' })
        }
    }
}
