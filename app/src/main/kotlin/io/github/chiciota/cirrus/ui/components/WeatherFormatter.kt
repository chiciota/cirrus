package io.github.chiciota.cirrus.ui.components

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalResources
import io.github.chiciota.cirrus.R
import io.github.chiciota.cirrus.domain.UnitConversions
import io.github.chiciota.cirrus.domain.model.AppSettings
import io.github.chiciota.cirrus.domain.model.LunarPhase
import io.github.chiciota.cirrus.domain.model.MetricKind
import io.github.chiciota.cirrus.domain.model.PressureTendency
import io.github.chiciota.cirrus.domain.model.PressureUnit
import io.github.chiciota.cirrus.domain.model.SeriesId
import io.github.chiciota.cirrus.domain.model.TimelineSlot
import io.github.chiciota.cirrus.domain.model.WindSpeedUnit
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.floor
import kotlin.math.roundToInt

/** Localized, unit-aware text for every weather value shown on cards, charts and to TalkBack. */
class WeatherFormatter(
    private val resources: Resources,
    private val settings: AppSettings,
    private val locale: Locale,
) {
    // region Rounded values for cards

    fun temperature(celsius: Double?): String {
        if (celsius == null) return resources.getString(R.string.value_missing)
        val converted = UnitConversions.convertTemperature(celsius, settings.temperatureUnit)
        return withMinusSign(resources.getString(R.string.temp_degree_value, converted.roundToInt()))
    }

    fun wind(kmh: Double): String {
        val converted = UnitConversions.convertWindSpeed(kmh, settings.windSpeedUnit)
        return when (settings.windSpeedUnit) {
            WindSpeedUnit.KMH -> resources.getString(R.string.unit_kmh_value, converted.roundToInt())
            WindSpeedUnit.MS -> resources.getString(R.string.unit_ms_value, converted)
            WindSpeedUnit.MPH -> resources.getString(R.string.unit_mph_value, converted.roundToInt())
        }
    }

    fun pressure(hpa: Double): String {
        val converted = UnitConversions.convertPressure(hpa, settings.pressureUnit).roundToInt()
        return when (settings.pressureUnit) {
            PressureUnit.HPA -> resources.getString(R.string.unit_hpa_value, converted)
            PressureUnit.MMHG -> resources.getString(R.string.unit_mmhg_value, converted)
        }
    }

    /** From 10 km on, a tenth of a kilometre would only pretend to be exact. */
    fun visibility(meters: Double): String = if (meters >= WHOLE_KM_FROM_METERS) {
        resources.getString(R.string.unit_km_whole, (meters / METERS_PER_KM).roundToInt())
    } else {
        exactVisibility(meters)
    }

    private fun exactVisibility(meters: Double): String = if (meters >= METERS_PER_KM) {
        resources.getString(R.string.unit_km_value, meters / METERS_PER_KM)
    } else {
        resources.getString(R.string.unit_m_value, meters.roundToInt())
    }

    fun percent(value: Int): String = resources.getString(R.string.unit_percent_value, value)

    fun chance(percent: Int): String {
        val rounded = roundedChance(percent)
        return if (rounded == 0 && percent > 0) {
            resources.getString(R.string.unit_percent_below, CHANCE_STEP)
        } else {
            percent(rounded)
        }
    }

    fun millimeters(value: Double): String = resources.getString(R.string.unit_mm_value, value)

    /** Lowest and highest value of a run, such as "1008–1017 hPa". */
    fun range(id: SeriesId, values: List<Double?>): String? {
        val low = values.filterNotNull().minOrNull() ?: return null
        val high = values.filterNotNull().max()
        val highText = if (id == SeriesId.PRESSURE) pressure(high) else visibility(high)
        val lowText = axis(id, toDisplay(id, low).roundToInt().toDouble(), step = 1.0)
        val isFlat = lowText == axis(id, toDisplay(id, high).roundToInt().toDouble(), step = 1.0)
        return if (isFlat) highText else "$lowText–$highText"
    }

    // endregion

    // region Chart values

    /** Converts a stored metric value to the unit used on the chart axis. */
    fun toDisplay(id: SeriesId, value: Double): Double = when (id) {
        SeriesId.TEMPERATURE, SeriesId.APPARENT_TEMPERATURE, SeriesId.DEW_POINT ->
            UnitConversions.convertTemperature(value, settings.temperatureUnit)

        SeriesId.WIND_SPEED, SeriesId.WIND_GUSTS ->
            UnitConversions.convertWindSpeed(value, settings.windSpeedUnit)

        SeriesId.PRESSURE -> UnitConversions.convertPressure(value, settings.pressureUnit)
        SeriesId.VISIBILITY -> value / METERS_PER_KM
        SeriesId.DAYLIGHT_MINUTES -> value / MINUTES_PER_HOUR
        else -> value
    }

    /** The value as delivered by the API, with its unit. */
    fun exact(id: SeriesId, value: Double): String {
        val display = withoutNegativeZero(toDisplay(id, value))
        return when (id) {
            SeriesId.TEMPERATURE,
            SeriesId.APPARENT_TEMPERATURE,
            SeriesId.DEW_POINT,
            SeriesId.SUN_ALTITUDE,
            SeriesId.MOON_ALTITUDE,
            -> withMinusSign(resources.getString(R.string.unit_degree_exact, display))

            SeriesId.PRECIPITATION_AMOUNT -> millimeters(display)
            SeriesId.PRECIPITATION_PROBABILITY,
            SeriesId.HUMIDITY,
            SeriesId.MOON_ILLUMINATION,
            -> percent(display.roundToInt())

            SeriesId.WIND_SPEED, SeriesId.WIND_GUSTS -> resources.getString(
                when (settings.windSpeedUnit) {
                    WindSpeedUnit.KMH -> R.string.unit_kmh_exact
                    WindSpeedUnit.MS -> R.string.unit_ms_value
                    WindSpeedUnit.MPH -> R.string.unit_mph_exact
                },
                display,
            )

            SeriesId.UV_INDEX -> resources.getString(R.string.unit_decimal_exact, display)
            SeriesId.EUROPEAN_AQI -> resources.getString(R.string.unit_integer, display.roundToInt())
            SeriesId.PRESSURE -> resources.getString(
                when (settings.pressureUnit) {
                    PressureUnit.HPA -> R.string.unit_hpa_exact
                    PressureUnit.MMHG -> R.string.unit_mmhg_exact
                },
                display,
            )

            SeriesId.VISIBILITY -> exactVisibility(value)
            SeriesId.POLLEN_ALDER,
            SeriesId.POLLEN_BIRCH,
            SeriesId.POLLEN_GRASS,
            SeriesId.POLLEN_MUGWORT,
            SeriesId.POLLEN_OLIVE,
            SeriesId.POLLEN_RAGWEED,
            -> resources.getString(R.string.unit_grains_exact, display)

            SeriesId.DAYLIGHT_MINUTES -> duration(value)
        }
    }

    fun exactOrMissing(id: SeriesId, value: Double?, low: Double? = null): String = when {
        value == null -> resources.getString(R.string.chart_no_data)
        low == null -> exact(id, value)
        else -> resources.getString(R.string.chart_range_value, exact(id, low), exact(id, value))
    }

    /** Short tick label for a value that is already in display units. */
    fun axis(id: SeriesId, display: Double, step: Double): String = when (id) {
        SeriesId.TEMPERATURE,
        SeriesId.APPARENT_TEMPERATURE,
        SeriesId.DEW_POINT,
        SeriesId.SUN_ALTITUDE,
        SeriesId.MOON_ALTITUDE,
        -> withMinusSign(resources.getString(R.string.axis_degree, number(display, step)))

        SeriesId.PRECIPITATION_PROBABILITY,
        SeriesId.HUMIDITY,
        SeriesId.MOON_ILLUMINATION,
        -> percent(display.roundToInt())

        SeriesId.DAYLIGHT_MINUTES -> {
            val minutes = (display * MINUTES_PER_HOUR).roundToInt()
            resources.getString(R.string.axis_hours_minutes, minutes / 60, minutes % 60)
        }

        else -> number(display, step)
    }

    fun duration(minutes: Double): String {
        val total = minutes.roundToInt()
        return resources.getString(R.string.duration_hours_minutes, total / 60, total % 60)
    }

    private fun number(value: Double, step: Double): String {
        val normalized = withoutNegativeZero(value)
        return if (floor(step) == step) {
            String.format(locale, "%d", normalized.roundToInt())
        } else {
            String.format(locale, "%.1f", normalized)
        }
    }

    // endregion

    // region Names

    fun metricTitle(kind: MetricKind): String = resources.getString(
        when (kind) {
            MetricKind.TEMPERATURE -> R.string.metric_temperature
            MetricKind.PRECIPITATION -> R.string.metric_precipitation
            MetricKind.WIND -> R.string.metric_wind
            MetricKind.UV -> R.string.metric_uv
            MetricKind.AIR_QUALITY -> R.string.metric_air_quality
            MetricKind.HUMIDITY -> R.string.metric_humidity
            MetricKind.PRESSURE -> R.string.metric_pressure
            MetricKind.VISIBILITY -> R.string.metric_visibility
            MetricKind.POLLEN -> R.string.metric_pollen
            MetricKind.SUN -> R.string.metric_sun
            MetricKind.MOON -> R.string.metric_moon
        },
    )

    fun seriesName(id: SeriesId): String = resources.getString(
        when (id) {
            SeriesId.TEMPERATURE -> R.string.metric_temperature
            SeriesId.APPARENT_TEMPERATURE -> R.string.series_feels_like
            SeriesId.PRECIPITATION_AMOUNT -> R.string.series_amount
            SeriesId.PRECIPITATION_PROBABILITY -> R.string.series_chance
            SeriesId.WIND_SPEED -> R.string.metric_wind
            SeriesId.WIND_GUSTS -> R.string.series_gusts
            SeriesId.UV_INDEX -> R.string.metric_uv
            SeriesId.EUROPEAN_AQI -> R.string.series_european_aqi
            SeriesId.HUMIDITY -> R.string.metric_humidity
            SeriesId.DEW_POINT -> R.string.series_dew_point
            SeriesId.PRESSURE -> R.string.metric_pressure
            SeriesId.VISIBILITY -> R.string.metric_visibility
            SeriesId.POLLEN_ALDER -> R.string.pollen_alder
            SeriesId.POLLEN_BIRCH -> R.string.pollen_birch
            SeriesId.POLLEN_GRASS -> R.string.pollen_grass
            SeriesId.POLLEN_MUGWORT -> R.string.pollen_mugwort
            SeriesId.POLLEN_OLIVE -> R.string.pollen_olive
            SeriesId.POLLEN_RAGWEED -> R.string.pollen_ragweed
            SeriesId.SUN_ALTITUDE -> R.string.series_sun_height
            SeriesId.DAYLIGHT_MINUTES -> R.string.series_daylight
            SeriesId.MOON_ALTITUDE -> R.string.series_moon_height
            SeriesId.MOON_ILLUMINATION -> R.string.series_illuminated
        },
    )

    fun uvLevel(index: Double): String = resources.getString(
        when {
            index < 3.0 -> R.string.metric_uv_low
            index < 6.0 -> R.string.metric_uv_moderate
            index < 8.0 -> R.string.metric_uv_high
            index < 11.0 -> R.string.metric_uv_very_high
            else -> R.string.metric_uv_extreme
        },
    )

    fun aqiLevel(europeanAqi: Int): String = resources.getString(
        when {
            europeanAqi <= 20 -> R.string.metric_aqi_good
            europeanAqi <= 40 -> R.string.metric_aqi_fair
            europeanAqi <= 60 -> R.string.metric_aqi_moderate
            europeanAqi <= 80 -> R.string.metric_aqi_poor
            europeanAqi <= 100 -> R.string.metric_aqi_very_poor
            else -> R.string.metric_aqi_extremely_poor
        },
    )

    fun tendency(tendency: PressureTendency): String = resources.getString(
        when (tendency) {
            PressureTendency.RISING -> R.string.pressure_rising
            PressureTendency.STEADY -> R.string.pressure_steady
            PressureTendency.FALLING -> R.string.pressure_falling
        },
    )

    fun lunarPhase(phase: LunarPhase): String = resources.getString(
        when (phase) {
            LunarPhase.NEW_MOON -> R.string.moon_new
            LunarPhase.WAXING_CRESCENT -> R.string.moon_waxing_crescent
            LunarPhase.FIRST_QUARTER -> R.string.moon_first_quarter
            LunarPhase.WAXING_GIBBOUS -> R.string.moon_waxing_gibbous
            LunarPhase.FULL_MOON -> R.string.moon_full
            LunarPhase.WANING_GIBBOUS -> R.string.moon_waning_gibbous
            LunarPhase.LAST_QUARTER -> R.string.moon_last_quarter
            LunarPhase.WANING_CRESCENT -> R.string.moon_waning_crescent
        },
    )

    /** Compass point the wind blows from, e.g. "NW". */
    fun compassPoint(degrees: Int): String {
        val points = resources.getStringArray(R.array.compass_points)
        val sector = 360.0 / points.size
        return points[(degrees.mod(360) / sector).roundToInt() % points.size]
    }

    fun windFrom(degrees: Int): String =
        resources.getString(R.string.metric_wind_from, compassPoint(degrees))

    // endregion

    // region Time

    fun hour(hourOfDay: Int): String = resources.getString(R.string.summary_hour_format, hourOfDay)

    fun shortDay(dateIso: String): String = parse(dateIso)
        ?.dayOfWeek
        ?.getDisplayName(TextStyle.SHORT, locale)
        ?.let(::capitalized)
        ?: dateIso

    /** "Mon 14:00" for another day than [referenceDateIso], otherwise just "14:00". */
    fun slot(slot: TimelineSlot, referenceDateIso: String): String = when (slot) {
        is TimelineSlot.Day -> date(slot.dateIso, "EEE, d MMM")
        is TimelineSlot.Hour -> withDay(hour(slot.hourOfDay), slot.dateIso, referenceDateIso)
    }

    fun spokenSlot(slot: TimelineSlot, referenceDateIso: String): String = when (slot) {
        is TimelineSlot.Day -> date(slot.dateIso, "EEEE, d MMMM")
        is TimelineSlot.Hour -> slot(slot, referenceDateIso)
    }

    fun timeOfDay(epochSeconds: Long, zone: ZoneId, referenceDateIso: String): String {
        val local = Instant.ofEpochSecond(epochSeconds).atZone(zone)
        return withDay(
            time = DateTimeFormatter.ofPattern("HH:mm", locale).format(local),
            dateIso = local.toLocalDate().toString(),
            referenceDateIso = referenceDateIso,
        )
    }

    fun dayAndMonth(epochSeconds: Long, zone: ZoneId): String =
        date(Instant.ofEpochSecond(epochSeconds).atZone(zone).toLocalDate().toString(), "d MMMM")

    fun shortDate(dateIso: String): String = date(dateIso, "d MMM")

    private fun withDay(time: String, dateIso: String, referenceDateIso: String): String =
        if (dateIso == referenceDateIso) time else "${shortDay(dateIso)} $time"

    private fun date(dateIso: String, pattern: String): String =
        parse(dateIso)?.let { capitalized(DateTimeFormatter.ofPattern(pattern, locale).format(it)) } ?: dateIso

    private fun parse(dateIso: String): LocalDate? =
        runCatching { LocalDate.parse(dateIso) }.getOrNull()

    private fun capitalized(text: String): String = text.replaceFirstChar { it.titlecase(locale) }

    // endregion

    private companion object {
        const val METERS_PER_KM = 1_000.0
        const val MINUTES_PER_HOUR = 60.0
        const val WHOLE_KM_FROM_METERS = 9_950.0
    }
}

/** Values that would print as "-0.0" become a plain zero. Everything else stays exact. */
internal fun withoutNegativeZero(value: Double): Double =
    if (value < 0.0 && value > -HALF_OF_LAST_DIGIT) 0.0 else value

/** For places where the unit is already written next to the numbers. */
internal fun String.withoutUnit(): String = substringBeforeLast(' ')

/** A chance in steps of five. The models are not better than that, and 35% is easier to read. */
internal fun roundedChance(percent: Int): Int = (percent / CHANCE_STEP.toDouble()).roundToInt() * CHANCE_STEP

private const val CHANCE_STEP = 5

/** A hyphen is too short next to large digits. */
private fun withMinusSign(text: String): String = text.replace('-', '−')

private const val HALF_OF_LAST_DIGIT = 0.05

@Composable
fun rememberWeatherFormatter(settings: AppSettings): WeatherFormatter {
    val resources = LocalResources.current
    val locale = resources.configuration.locales[0] ?: Locale.ENGLISH
    return remember(resources, settings, locale) { WeatherFormatter(resources, settings, locale) }
}
