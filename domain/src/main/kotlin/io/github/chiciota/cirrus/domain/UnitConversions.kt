package io.github.chiciota.cirrus.domain

import io.github.chiciota.cirrus.domain.model.PressureUnit
import io.github.chiciota.cirrus.domain.model.TemperatureUnit
import io.github.chiciota.cirrus.domain.model.WindSpeedUnit

object UnitConversions {
    private const val KMH_TO_MPH = 0.621371192
    private const val KMH_PER_MS = 3.6
    private const val HPA_TO_MMHG = 0.750061683

    fun convertTemperature(celsius: Double, unit: TemperatureUnit): Double = when (unit) {
        TemperatureUnit.CELSIUS -> celsius
        TemperatureUnit.FAHRENHEIT -> celsius * 9.0 / 5.0 + 32.0
    }

    fun convertWindSpeed(kmh: Double, unit: WindSpeedUnit): Double = when (unit) {
        WindSpeedUnit.KMH -> kmh
        WindSpeedUnit.MS -> kmh / KMH_PER_MS
        WindSpeedUnit.MPH -> kmh * KMH_TO_MPH
    }

    fun convertPressure(hpa: Double, unit: PressureUnit): Double = when (unit) {
        PressureUnit.HPA -> hpa
        PressureUnit.MMHG -> hpa * HPA_TO_MMHG
    }
}
