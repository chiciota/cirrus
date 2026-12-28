package io.github.chiciota.cirrus.domain.model

enum class MetricKind {
    TEMPERATURE,
    PRECIPITATION,
    WIND,
    UV,
    AIR_QUALITY,
    HUMIDITY,
    PRESSURE,
    VISIBILITY,
    POLLEN,
    SUN,
    MOON,
}

/** Identifies what a chart series measures. Values always stay in the domain (metric) unit. */
enum class SeriesId {
    TEMPERATURE,
    APPARENT_TEMPERATURE,
    PRECIPITATION_AMOUNT,
    PRECIPITATION_PROBABILITY,
    WIND_SPEED,
    WIND_GUSTS,
    UV_INDEX,
    EUROPEAN_AQI,
    HUMIDITY,
    DEW_POINT,
    PRESSURE,
    VISIBILITY,
    POLLEN_ALDER,
    POLLEN_BIRCH,
    POLLEN_GRASS,
    POLLEN_MUGWORT,
    POLLEN_OLIVE,
    POLLEN_RAGWEED,
    SUN_ALTITUDE,
    DAYLIGHT_MINUTES,
    MOON_ALTITUDE,
    MOON_ILLUMINATION,
}

enum class ChartForm {
    LINE,
    BARS,

    /** Floating bars drawn between [ChartSeries.lows] and [ChartSeries.values]. */
    RANGE,
}

sealed interface TimelineSlot {
    val dateIso: String

    data class Hour(
        val epochSeconds: Long,
        val hourOfDay: Int,
        override val dateIso: String,
    ) : TimelineSlot

    data class Day(
        override val dateIso: String,
    ) : TimelineSlot
}

/** A `null` entry means "no data for this slot" and must never be rendered as zero. */
data class ChartSeries(
    val id: SeriesId,
    val values: List<Double?>,
    val lows: List<Double?>? = null,
) {
    val hasData: Boolean get() = values.any { it != null }
}

data class ChartPanel(
    val form: ChartForm,
    val series: List<ChartSeries>,
)

data class MetricTimeline(
    val slots: List<TimelineSlot>,
    val panels: List<ChartPanel>,
    val windDirectionsDegrees: List<Int?>? = null,
    val moonPhaseAnglesDegrees: List<Double>? = null,
)

data class MetricDetail(
    val kind: MetricKind,
    val hourly: MetricTimeline?,
    val daily: MetricTimeline?,
)
