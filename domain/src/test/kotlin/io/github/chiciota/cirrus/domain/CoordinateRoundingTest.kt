package io.github.chiciota.cirrus.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class CoordinateRoundingTest {

    @Test
    fun roundsPositiveAndNegativeCoordinatesToTwoDecimals() {
        assertEquals(44.43, CoordinateRounding.round(44.43225), 0.0)
        assertEquals(26.11, CoordinateRounding.round(26.10626), 0.0)
        assertEquals(44.44, CoordinateRounding.round(44.435), 0.0)
        assertEquals(-74.01, CoordinateRounding.round(-74.0060), 0.0)
        assertEquals(-33.87, CoordinateRounding.round(-33.8688), 0.0)
    }

    @Test
    fun normalizesNegativeZeroToPositiveZero() {
        val rounded = CoordinateRounding.round(-0.001)
        assertEquals(0.0, rounded, 0.0)
        assertEquals(java.lang.Double.doubleToRawLongBits(0.0), java.lang.Double.doubleToRawLongBits(rounded))
    }

    @Test
    fun roundPairRoundsBothLatitudeAndLongitude() {
        val (lat, lon) = CoordinateRounding.roundPair(44.432259, 26.106261)
        assertEquals(44.43, lat, 0.0)
        assertEquals(26.11, lon, 0.0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNaNCoordinate() {
        CoordinateRounding.round(Double.NaN)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInfiniteCoordinate() {
        CoordinateRounding.round(Double.POSITIVE_INFINITY)
    }
}
