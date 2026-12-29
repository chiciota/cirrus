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

    @Test
    fun chancesAreRoundedToStepsOfFive() {
        assertEquals(listOf(0, 0, 5, 35, 40, 65, 100), listOf(0, 2, 3, 37, 38, 67, 100).map(::roundedChance))
    }

    private fun format(value: Double): String =
        String.format(Locale.ENGLISH, "%.1f", withoutNegativeZero(value))
}
