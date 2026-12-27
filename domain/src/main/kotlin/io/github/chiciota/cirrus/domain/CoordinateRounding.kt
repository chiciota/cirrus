package io.github.chiciota.cirrus.domain

import java.math.BigDecimal
import java.math.RoundingMode

object CoordinateRounding {
    private const val DECIMAL_PLACES = 2

    fun round(coordinate: Double): Double {
        require(coordinate.isFinite()) { "Coordinate must be finite, was $coordinate" }
        val rounded = BigDecimal.valueOf(coordinate)
            .setScale(DECIMAL_PLACES, RoundingMode.HALF_UP)
            .toDouble()
        return if (rounded == 0.0) 0.0 else rounded
    }

    fun roundPair(latitude: Double, longitude: Double): Pair<Double, Double> =
        round(latitude) to round(longitude)
}
