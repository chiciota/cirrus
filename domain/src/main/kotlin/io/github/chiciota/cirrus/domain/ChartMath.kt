package io.github.chiciota.cirrus.domain

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round

data class ChartScale(
    val min: Double,
    val max: Double,
    val step: Double,
) {
    val ticks: List<Double>
        get() {
            val count = round((max - min) / step).toInt()
            return (0..count).map { min + it * step }
        }

    /** 0 = bottom of the plot, 1 = top. */
    fun fraction(value: Double): Float =
        ((value - min) / (max - min)).coerceIn(0.0, 1.0).toFloat()
}

object ChartMath {

    private const val TARGET_INTERVALS = 4
    private val NICE_STEPS = doubleArrayOf(1.0, 2.0, 2.5, 5.0, 10.0)

    /**
     * Rounds a data range outwards to clean tick values.
     *
     * @param minSpan prevents tiny fluctuations (0.1 mm of rain, 1 hPa) from filling the whole plot.
     * @param cap hard upper bound for bounded measures such as percentages.
     */
    fun niceScale(
        dataMin: Double,
        dataMax: Double,
        minSpan: Double,
        zeroBased: Boolean,
        cap: Double? = null,
    ): ChartScale {
        require(minSpan > 0.0) { "minSpan must be positive" }
        var low = if (zeroBased) min(0.0, dataMin) else dataMin
        var high = max(low, dataMax)
        if (high - low < minSpan) {
            if (zeroBased) {
                high = low + minSpan
            } else {
                val centre = (low + high) / 2.0
                low = centre - minSpan / 2.0
                high = centre + minSpan / 2.0
            }
        }
        val step = niceStep((high - low) / TARGET_INTERVALS)
        val scaleMin = floor(low / step + ROUNDING_TOLERANCE) * step
        val scaleMax = ceil(high / step - ROUNDING_TOLERANCE) * step
        return ChartScale(
            min = scaleMin,
            max = if (cap != null) min(scaleMax, cap) else scaleMax,
            step = step,
        )
    }

    /**
     * Fritsch-Carlson tangents for evenly spaced points. The resulting cubic never overshoots its
     * data, so a smoothed line cannot suggest values the forecast does not contain.
     */
    fun monotoneTangents(values: List<Double>): List<Double> {
        if (values.size < 2) return List(values.size) { 0.0 }
        val slopes = values.zipWithNext { a, b -> b - a }
        val tangents = MutableList(values.size) { index ->
            when (index) {
                0 -> slopes.first()
                values.lastIndex -> slopes.last()
                else -> {
                    val before = slopes[index - 1]
                    val after = slopes[index]
                    if (before * after <= 0.0) 0.0 else (before + after) / 2.0
                }
            }
        }
        slopes.forEachIndexed { index, slope ->
            if (slope == 0.0) {
                tangents[index] = 0.0
                tangents[index + 1] = 0.0
            } else {
                val limit = 3.0 * abs(slope)
                tangents[index] = tangents[index].coerceIn(-limit, limit)
                tangents[index + 1] = tangents[index + 1].coerceIn(-limit, limit)
            }
        }
        return tangents
    }

    private fun niceStep(rawStep: Double): Double {
        val magnitude = 10.0.pow(floor(log10(rawStep)))
        val normalized = rawStep / magnitude
        return NICE_STEPS.first { it >= normalized - ROUNDING_TOLERANCE } * magnitude
    }

    private const val ROUNDING_TOLERANCE = 1e-9
}
