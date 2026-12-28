package io.github.chiciota.cirrus.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartMathTest {

    @Test
    fun zeroBasedScaleUsesCleanTicksAndContainsData() {
        val scale = ChartMath.niceScale(3.0, 37.0, minSpan = 10.0, zeroBased = true)

        assertEquals(listOf(0.0, 10.0, 20.0, 30.0, 40.0), scale.ticks)
        assertEquals(0f, scale.fraction(0.0), 0f)
        assertEquals(1f, scale.fraction(40.0), 0f)
    }

    @Test
    fun tinyRainAmountDoesNotFillThePlot() {
        val scale = ChartMath.niceScale(0.0, 0.1, minSpan = 2.0, zeroBased = true)

        assertTrue(scale.max >= 2.0)
        assertTrue(scale.fraction(0.1) <= 0.05f)
    }

    @Test
    fun flatPressureStaysCentredInsteadOfDividingByZero() {
        val scale = ChartMath.niceScale(1016.0, 1016.0, minSpan = 8.0, zeroBased = false)

        assertTrue(scale.min < 1016.0 && scale.max > 1016.0)
        assertEquals(0.5f, scale.fraction(1016.0), 0.13f)
    }

    @Test
    fun negativeTemperaturesAreCovered() {
        val scale = ChartMath.niceScale(-13.4, -2.1, minSpan = 6.0, zeroBased = false)

        assertTrue(scale.min <= -13.4 && scale.max >= -2.1)
        assertTrue(scale.ticks.all { it % scale.step == 0.0 })
    }

    @Test
    fun percentagesNeverExceedTheirCap() {
        val scale = ChartMath.niceScale(4.0, 100.0, minSpan = 100.0, zeroBased = true, cap = 100.0)

        assertEquals(100.0, scale.max, 0.0)
        assertEquals(listOf(0.0, 25.0, 50.0, 75.0, 100.0), scale.ticks)
    }

    @Test
    fun monotoneTangentsNeverOvershootData() {
        val values = listOf(0.0, 0.0, 5.0, 5.0, 1.0, 0.0, 0.0, 9.0)
        val tangents = ChartMath.monotoneTangents(values)

        values.zipWithNext().forEachIndexed { index, (start, end) ->
            val low = minOf(start, end) - 1e-9
            val high = maxOf(start, end) + 1e-9
            for (step in 0..20) {
                val t = step / 20.0
                val value = hermite(start, end, tangents[index], tangents[index + 1], t)
                assertTrue("overshoot at $index+$t: $value", value in low..high)
            }
        }
    }

    private fun hermite(a: Double, b: Double, ma: Double, mb: Double, t: Double): Double {
        val t2 = t * t
        val t3 = t2 * t
        return (2 * t3 - 3 * t2 + 1) * a + (t3 - 2 * t2 + t) * ma +
            (-2 * t3 + 3 * t2) * b + (t3 - t2) * mb
    }
}
