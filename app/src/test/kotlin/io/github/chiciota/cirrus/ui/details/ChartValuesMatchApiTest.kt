package io.github.chiciota.cirrus.ui.details

import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoAirQualityResponse
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoForecastResponse
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoMapper
import io.github.chiciota.cirrus.domain.MetricDetailBuilder
import io.github.chiciota.cirrus.domain.model.MetricDetail
import io.github.chiciota.cirrus.domain.model.MetricKind
import io.github.chiciota.cirrus.domain.model.MetricTimeline
import io.github.chiciota.cirrus.domain.model.SeriesId
import io.github.chiciota.cirrus.domain.model.WeatherForecast
import io.github.chiciota.cirrus.domain.model.WeatherModel
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Compares every plotted value with the raw JSON of recorded Open-Meteo responses. The JSON is read
 * here without the app's own DTOs, so a wrong field name or a shifted hour cannot hide.
 */
class ChartValuesMatchApiTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }
    private val zone = ZoneId.of("Europe/Bucharest")
    private val now = LocalDateTime.of(2026, 12, 27, 20, 45).atZone(zone).toEpochSecond()
    private val firstHour = "2026-12-27T20:00"
    private val today = "2026-12-27"

    @Test
    fun hourlyWeatherSeriesEqualTheRawResponse() {
        val raw = rawFixture("forecast_bucharest_auto.json").getValue("hourly").jsonObject
        val fields = mapOf(
            MetricKind.TEMPERATURE to listOf(
                SeriesId.TEMPERATURE to "temperature_2m",
                SeriesId.APPARENT_TEMPERATURE to "apparent_temperature",
            ),
            MetricKind.PRECIPITATION to listOf(
                SeriesId.PRECIPITATION_AMOUNT to "precipitation",
                SeriesId.PRECIPITATION_PROBABILITY to "precipitation_probability",
            ),
            MetricKind.WIND to listOf(
                SeriesId.WIND_SPEED to "wind_speed_10m",
                SeriesId.WIND_GUSTS to "wind_gusts_10m",
            ),
            MetricKind.UV to listOf(SeriesId.UV_INDEX to "uv_index"),
            MetricKind.HUMIDITY to listOf(
                SeriesId.HUMIDITY to "relative_humidity_2m",
                SeriesId.DEW_POINT to "dew_point_2m",
            ),
            MetricKind.PRESSURE to listOf(SeriesId.PRESSURE to "pressure_msl"),
            MetricKind.VISIBILITY to listOf(SeriesId.VISIBILITY to "visibility"),
        )
        for ((kind, series) in fields) {
            val timeline = requireNotNull(detail(kind)?.hourly) { "$kind has no hourly timeline" }
            for ((id, field) in series) {
                assertEquals("$kind $field", raw.window(field, firstHour, 24), timeline.valuesOf(id))
            }
        }
        val directions = requireNotNull(detail(MetricKind.WIND)?.hourly?.windDirectionsDegrees)
        assertEquals(
            raw.window("wind_direction_10m", firstHour, 24).map { it?.toInt() },
            directions,
        )
    }

    @Test
    fun dailyWeatherSeriesEqualTheRawResponse() {
        val raw = rawFixture("forecast_bucharest_auto.json").getValue("daily").jsonObject
        val fields = mapOf(
            MetricKind.PRECIPITATION to listOf(
                SeriesId.PRECIPITATION_AMOUNT to "precipitation_sum",
                SeriesId.PRECIPITATION_PROBABILITY to "precipitation_probability_max",
            ),
            MetricKind.WIND to listOf(
                SeriesId.WIND_SPEED to "wind_speed_10m_max",
                SeriesId.WIND_GUSTS to "wind_gusts_10m_max",
            ),
            MetricKind.UV to listOf(SeriesId.UV_INDEX to "uv_index_max"),
        )
        for ((kind, series) in fields) {
            val timeline = requireNotNull(detail(kind)?.daily) { "$kind has no daily timeline" }
            for ((id, field) in series) {
                assertEquals("$kind $field", raw.window(field, today, 10), timeline.valuesOf(id))
            }
        }
        val range = requireNotNull(detail(MetricKind.TEMPERATURE)?.daily).panels.single().series.single()
        assertEquals(raw.window("temperature_2m_max", today, 10), range.values)
        assertEquals(raw.window("temperature_2m_min", today, 10), range.lows)
    }

    @Test
    fun dailyHumidityRangeSpansTheRawHoursOfThatDay() {
        val raw = rawFixture("forecast_bucharest_auto.json").getValue("hourly").jsonObject
        val timeline = requireNotNull(detail(MetricKind.HUMIDITY)?.daily)
        val range = timeline.panels.first().series.single()

        timeline.slots.forEachIndexed { index, slot ->
            val hours = raw.window("relative_humidity_2m", "${slot.dateIso}T00:00", 24).filterNotNull()
            assertEquals(slot.dateIso, hours.max(), range.values[index])
            assertEquals(slot.dateIso, hours.min(), range.lows?.get(index))
        }
    }

    @Test
    fun airQualityAndPollenSeriesEqualTheRawResponse() {
        val raw = rawFixture(AIR_FIXTURE).getValue("hourly").jsonObject
        val airQuality = requireNotNull(detail(MetricKind.AIR_QUALITY)?.hourly)
        assertEquals(
            raw.window("european_aqi", firstHour, airQuality.slots.size),
            airQuality.valuesOf(SeriesId.EUROPEAN_AQI),
        )

        val pollen = requireNotNull(detail(MetricKind.POLLEN)?.hourly)
        assertEquals(
            raw.window("alder_pollen", firstHour, pollen.slots.size),
            pollen.valuesOf(SeriesId.POLLEN_ALDER),
        )
    }

    @Test
    fun iconHasNoUvOrVisibilityChartAndStopsAtItsOwnHorizon() {
        val icon = forecast("forecast_bucharest_icon.json", WeatherModel.ICON, withAir = false)

        assertNull(detail(MetricKind.UV, icon))
        assertNull(detail(MetricKind.VISIBILITY, icon))

        val days = requireNotNull(detail(MetricKind.TEMPERATURE, icon)?.daily)
        assertTrue("ICON days: ${days.slots.size}", days.slots.size in 6..8)
        assertTrue(days.panels.single().series.single().values.last() != null)
    }

    private fun detail(
        kind: MetricKind,
        forecast: WeatherForecast = forecast("forecast_bucharest_auto.json", WeatherModel.AUTO),
    ): MetricDetail? = MetricDetailBuilder.build(kind, forecast, 44.43, 26.10, now, zone)

    private fun forecast(
        fixture: String,
        model: WeatherModel,
        withAir: Boolean = true,
    ): WeatherForecast {
        val base = OpenMeteoMapper.toDomainForecast(
            response = json.decodeFromString<OpenMeteoForecastResponse>(text(fixture)),
            placeId = 1L,
            model = model,
            fetchedAtEpochMillis = 0L,
        )
        if (!withAir) return base
        val air = json.decodeFromString<OpenMeteoAirQualityResponse>(text(AIR_FIXTURE))
        return base.copy(airQuality = OpenMeteoMapper.toDomainAirQuality(air))
    }

    private fun MetricTimeline.valuesOf(id: SeriesId): List<Double?> =
        panels.flatMap { it.series }.single { it.id == id }.values

    /** [count] values of [field], starting at the slot whose local time is [start]. */
    private fun JsonObject.window(field: String, start: String, count: Int): List<Double?> {
        val first = getValue("time").jsonArray.indexOfFirst { it.jsonPrimitive.content == start }
        require(first >= 0) { "$start is not in the fixture" }
        val values: JsonArray = getValue(field).jsonArray
        return List(count) { values[first + it].jsonPrimitive.doubleOrNull }
    }

    private fun rawFixture(name: String): JsonObject = json.parseToJsonElement(text(name)).jsonObject

    private fun text(name: String): String =
        requireNotNull(javaClass.classLoader?.getResource("fixtures/$name")) { "Missing $name" }.readText()

    private companion object {
        const val AIR_FIXTURE = "air_quality_bucharest.json"
    }
}
