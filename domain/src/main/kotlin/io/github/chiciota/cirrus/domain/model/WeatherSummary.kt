package io.github.chiciota.cirrus.domain.model

data class WeatherSummary(
    val comparison: TemperatureComparison,
    val event: SummaryEvent,
)

enum class ComparisonReference {
    TODAY_VS_YESTERDAY,
    TOMORROW_VS_TODAY,
}

sealed interface TemperatureComparison {
    data class Warmer(
        val deltaCelsius: Double,
        val reference: ComparisonReference,
    ) : TemperatureComparison

    data class Colder(
        val deltaCelsius: Double,
        val reference: ComparisonReference,
    ) : TemperatureComparison

    data class Similar(
        val reference: ComparisonReference,
    ) : TemperatureComparison

    data object Unavailable : TemperatureComparison
}

sealed interface PrecipitationTiming {
    data class StartsAfter(val hourOfDay: Int) : PrecipitationTiming
    data class StopsAt(val hourOfDay: Int) : PrecipitationTiming
    data object Continues : PrecipitationTiming
}

sealed interface SummaryEvent {
    /** [hourOfDay] is null when the event is already active in the current hour. */
    data class Thunderstorm(val hourOfDay: Int?) : SummaryEvent
    data class FreezingRain(val hourOfDay: Int?) : SummaryEvent
    data class Snow(val timing: PrecipitationTiming) : SummaryEvent
    data class Rain(val timing: PrecipitationTiming) : SummaryEvent
    data class StrongWind(val hourOfDay: Int?) : SummaryEvent
    data class Fog(val hourOfDay: Int?) : SummaryEvent
    data class Frost(val hourOfDay: Int?) : SummaryEvent
    data class HighUv(val hourOfDay: Int?) : SummaryEvent
    data object None : SummaryEvent
}
