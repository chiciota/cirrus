package io.github.chiciota.cirrus.ui.components

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherFormatterTest {

    @Test
    fun onlyNegativeZeroIsRewritten() {
        assertEquals("0.0", format(-0.04))
        assertEquals("-0.1", format(-0.05))
        assertEquals("-0.1", format(-0.1))
    }

    @Test
    fun smallPositiveValuesAreNotRoundedAway() {
        assertEquals(0.05, withoutNegativeZero(0.05), 0.0)
        assertEquals("0.1", format(0.05))
        assertEquals("0.0", format(0.0))
    }

    private fun format(value: Double): String =
        String.format(Locale.ENGLISH, "%.1f", withoutNegativeZero(value))
}
