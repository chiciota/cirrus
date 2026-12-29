package io.github.chiciota.cirrus.ui.home

import io.github.chiciota.cirrus.domain.model.AppSettings
import io.github.chiciota.cirrus.domain.model.MetricKind
import io.github.chiciota.cirrus.domain.model.MoonInfo
import io.github.chiciota.cirrus.domain.model.PlaceAlert
import io.github.chiciota.cirrus.domain.model.PressureTendency
import io.github.chiciota.cirrus.domain.model.SavedPlace
import io.github.chiciota.cirrus.domain.model.SeriesId
import io.github.chiciota.cirrus.domain.model.SunDay
import io.github.chiciota.cirrus.domain.model.WeatherAtmosphere
import io.github.chiciota.cirrus.domain.model.WeatherSummary
import io.github.chiciota.cirrus.ui.places.LocationErrorKind
import java.time.ZoneId
import kotlin.math.roundToInt

sealed interface PlaceWeatherPage {
    val place: SavedPlace

    data class Loading(
        override val place: SavedPlace,
    ) : PlaceWeatherPage

    data class Error(
        override val place: SavedPlace,
    ) : PlaceWeatherPage

    data class Ready(
        override val place: SavedPlace,
        val content: HomeUiState.Content,
        /** Kept out of [content], so a check for new data never redraws the weather itself. */
        val isRefreshing: Boolean = false,
    ) : PlaceWeatherPage
}

data class HomeScreenState(
    /** False until the saved cities are read, so "no city" never flashes at start. */
    val isLoaded: Boolean = false,
    val pages: List<PlaceWeatherPage> = emptyList(),
    val selectedPlaceId: Long? = null,
    val settings: AppSettings = AppSettings(),
    val isLocating: Boolean = false,
    val locationNotice: LocationErrorKind? = null,
)

sealed interface HomeUiState {
    data object Empty : HomeUiState

    data class Loading(
        val cityName: String,
    ) : HomeUiState

    data class Error(
        val cityName: String,
    ) : HomeUiState

    data class Content(
        val place: SavedPlace,
        val zone: ZoneId,
        val atmosphere: WeatherAtmosphere,
        val currentTemperatureC: Double?,
        val apparentTemperatureC: Double?,
        val todayHighC: Double?,
        val todayLowC: Double?,
        val currentWeatherCode: Int?,
        val isDay: Boolean,
        val summary: WeatherSummary,
        val hourly: List<HourlyForecastItem>,
        val daily: List<DailyForecastItem>,
        val metrics: List<WeatherMetricItem>,
        val alerts: PlaceAlerts = PlaceAlerts(),
        val isOffline: Boolean = false,
        val updatedTimeLabel: String,
        /** County borders around the place, in kilometres from it. Empty outside Romania. */
        val nearbyBorders: List<FloatArray> = emptyList(),
    ) : HomeUiState
}

/** Official warnings of one place. A place outside Romania has none and is never "unavailable". */
data class PlaceAlerts(
    val items: List<PlaceAlert> = emptyList(),
    val countyName: String? = null,
    /** The source did not answer, so [items] may be incomplete. */
    val isUnavailable: Boolean = false,
    val lastCheckedEpochSeconds: Long? = null,
    /** Minute [items] was computed for; "today" and "tomorrow" are relative to it. */
    val evaluatedAtEpochSeconds: Long = 0L,
)

data class HourlyForecastItem(
    val epochSeconds: Long,
    val hourOfDay: Int,
    val isNow: Boolean,
    val weatherCode: Int?,
    val isDay: Boolean,
    val temperatureC: Double?,
    val precipitationProbabilityPercent: Int?,
)

data class DailyForecastItem(
    val dateIso: String,
    val isToday: Boolean,
    val weatherCode: Int?,
    val minTempC: Double?,
    val maxTempC: Double?,
    val precipitationProbabilityMaxPercent: Int?,
    val weekMinC: Double,
    val weekMaxC: Double,
    /** Marks "now" on today's bar; null for every other day. */
    val currentTempC: Double? = null,
)

/**
 * One detail card. An item exists only when its headline value is known, so a card without data is
 * absent instead of showing a made-up zero.
 */
sealed interface WeatherMetricItem {
    val kind: MetricKind

    /** Nothing worth a card right now: a zero that stays a zero. */
    val isQuiet: Boolean get() = false

    /** Amount, chance and bars all describe the same 24 hours, starting at [firstHourOfDay]. */
    data class Precipitation(
        val totalMm: Double,
        val maxProbabilityPercent: Int?,
        val hourlyMm: List<Double?>,
        val firstHourOfDay: Int,
    ) : WeatherMetricItem {
        override val kind = MetricKind.PRECIPITATION
        val isExpected: Boolean get() = totalMm > 0.0
    }

    data class Wind(
        val speedKmh: Double,
        val gustsKmh: Double?,
        val directionDegrees: Int? = null,
    ) : WeatherMetricItem {
        override val kind = MetricKind.WIND
    }

    data class Uv(
        val index: Double,
        val peakNext24Hours: Double? = null,
    ) : WeatherMetricItem {
        override val kind = MetricKind.UV
        override val isQuiet get() = index.roundToInt() == 0 && (peakNext24Hours ?: 0.0) < NOTABLE_UV_INDEX
    }

    data class AirQuality(
        val europeanAqi: Int,
    ) : WeatherMetricItem {
        override val kind = MetricKind.AIR_QUALITY
    }

    data class Humidity(
        val percent: Int,
        val dewPointC: Double?,
    ) : WeatherMetricItem {
        override val kind = MetricKind.HUMIDITY
    }

    data class Pressure(
        val hpa: Double,
        val tendency: PressureTendency? = null,
        val next24HoursHpa: List<Double?> = emptyList(),
    ) : WeatherMetricItem {
        override val kind = MetricKind.PRESSURE
    }

    data class Visibility(
        val meters: Double,
        val next24HoursMeters: List<Double?> = emptyList(),
    ) : WeatherMetricItem {
        override val kind = MetricKind.VISIBILITY
    }

    /** [grainsPerCubicMeter] belongs to [dominant], the most abundant pollen type right now. */
    data class Pollen(
        val dominant: SeriesId,
        val grainsPerCubicMeter: Double,
        val isExpectedLater: Boolean = false,
    ) : WeatherMetricItem {
        override val kind = MetricKind.POLLEN
        override val isQuiet get() = grainsPerCubicMeter.roundToInt() == 0 && !isExpectedLater
    }

    data class Sun(
        val day: SunDay,
        val sunriseTime: String?,
        val sunsetTime: String?,
        /** Height of the sun above the horizon in degrees, evenly spread from midnight to midnight. */
        val altitudesDegrees: List<Double>,
        /** Share of the day already elapsed. */
        val dayProgress: Float,
    ) : WeatherMetricItem {
        override val kind = MetricKind.SUN
    }

    data class Moon(
        val info: MoonInfo,
        /** The lit side is mirrored south of the equator. */
        val isSouthernHemisphere: Boolean,
    ) : WeatherMetricItem {
        override val kind = MetricKind.MOON
    }
}

/** From here on sun protection is recommended. */
const val NOTABLE_UV_INDEX = 3.0

/**
 * Rows of the detail cards. A card alone in its row is a wide one: rain when some is coming, and
 * the sun when that leaves the others in pairs. Quiet values share the last rows.
 */
fun arrangeMetrics(metrics: List<WeatherMetricItem>, columns: Int): List<List<WeatherMetricItem>> {
    val (quiet, shown) = metrics.partition { it.isQuiet }
    if (columns < 2) return (shown + quiet).map(::listOf)

    val rain = shown.firstOrNull { it is WeatherMetricItem.Precipitation && it.isExpected }
    val isOdd = (shown.size - (if (rain != null) 1 else 0)) % 2 == 1
    val sun = if (isOdd) shown.firstOrNull { it is WeatherMetricItem.Sun } else null

    val narrow = shown.filter { it != rain && it != sun }.chunked(columns)
    return listOfNotNull(rain?.let(::listOf)) + narrow + listOfNotNull(sun?.let(::listOf)) +
        quiet.chunked(columns)
}
