package io.github.chiciota.cirrus.domain

import io.github.chiciota.cirrus.domain.model.PressureUnit
import io.github.chiciota.cirrus.domain.model.TemperatureUnit
import io.github.chiciota.cirrus.domain.model.WindSpeedUnit
import org.junit.Assert.assertEquals
import org.junit.Test

class UnitConversionsTest {

    @Test
    fun convertsTemperatureBetweenCelsiusAndFahrenheit() {
        assertEquals(0.0, UnitConversions.convertTemperature(0.0, TemperatureUnit.CELSIUS), 0.001)
        assertEquals(32.0, UnitConversions.convertTemperature(0.0, TemperatureUnit.FAHRENHEIT), 0.001)
        assertEquals(68.0, UnitConversions.convertTemperature(20.0, TemperatureUnit.FAHRENHEIT), 0.001)
        assertEquals(14.0, UnitConversions.convertTemperature(-10.0, TemperatureUnit.FAHRENHEIT), 0.001)
    }

    @Test
    fun convertsWindSpeedBetweenKmhMsAndMph() {
        assertEquals(36.0, UnitConversions.convertWindSpeed(36.0, WindSpeedUnit.KMH), 0.001)
        assertEquals(10.0, UnitConversions.convertWindSpeed(36.0, WindSpeedUnit.MS), 0.001)
        assertEquals(62.137, UnitConversions.convertWindSpeed(100.0, WindSpeedUnit.MPH), 0.01)
    }

    @Test
    fun convertsPressureBetweenHpaAndMmhg() {
        assertEquals(1013.25, UnitConversions.convertPressure(1013.25, PressureUnit.HPA), 0.001)
        assertEquals(760.0, UnitConversions.convertPressure(1013.25, PressureUnit.MMHG), 0.1)
    }
}
