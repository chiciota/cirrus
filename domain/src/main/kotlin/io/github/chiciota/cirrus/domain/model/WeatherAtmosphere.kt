package io.github.chiciota.cirrus.domain.model

enum class WeatherVisualGroup {
    CLEAR,
    CLOUDY,
    FOG,
    PRECIPITATION,
    STORM,
}

enum class TimeOfDayBucket {
    DAWN,
    DAY,
    DUSK,
    NIGHT,
}

data class WeatherAtmosphere(
    val group: WeatherVisualGroup,
    val timeOfDay: TimeOfDayBucket,
)
