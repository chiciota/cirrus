package io.github.chiciota.cirrus.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/** The colour of a temperature. It is absolute, so 10° looks the same in January and in July. */
object ThermalScale {
    val CELSIUS = listOf(-15.0, -5.0, 2.0, 10.0, 18.0, 26.0, 34.0)

    fun colorAt(celsius: Double, inks: WeatherInks): Color {
        val next = CELSIUS.indexOfFirst { it >= celsius }
        return when (next) {
            -1 -> inks.thermal.last()
            0 -> inks.thermal.first()
            else -> {
                val from = CELSIUS[next - 1]
                val share = (celsius - from) / (CELSIUS[next] - from)
                lerp(inks.thermal[next - 1], inks.thermal[next], share.toFloat())
            }
        }
    }

    /** Stops for a horizontal gradient that runs from [low] to [high]. */
    fun stopsBetween(low: Double, high: Double, inks: WeatherInks): Array<Pair<Float, Color>> {
        val span = high - low
        if (span <= 0.0) return arrayOf(0f to colorAt(low, inks), 1f to colorAt(low, inks))
        val inner = CELSIUS.filter { it > low && it < high }
            .map { ((it - low) / span).toFloat() to colorAt(it, inks) }
        return (listOf(0f to colorAt(low, inks)) + inner + (1f to colorAt(high, inks))).toTypedArray()
    }
}
