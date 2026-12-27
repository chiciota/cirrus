package io.github.chiciota.cirrus.data.local

import io.github.chiciota.cirrus.data.local.entity.ForecastEntity
import io.github.chiciota.cirrus.domain.model.AirQuality
import io.github.chiciota.cirrus.domain.model.CurrentAirQuality
import io.github.chiciota.cirrus.domain.model.CurrentWeather
import io.github.chiciota.cirrus.domain.model.DailyWeather
import io.github.chiciota.cirrus.domain.model.HourlyAirQuality
import io.github.chiciota.cirrus.domain.model.HourlyWeather
import io.github.chiciota.cirrus.domain.model.PollenLevels
import io.github.chiciota.cirrus.domain.model.WeatherForecast
import io.github.chiciota.cirrus.domain.model.WeatherModel
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Singleton
class ForecastPayloadCodec @Inject constructor(
    private val json: Json,
) {
    fun toEntity(forecast: WeatherForecast): ForecastEntity {
        val payload = CachedForecastPayload(
            current = forecast.current?.toCached(),
            hourly = forecast.hourly.map { it.toCached() },
            daily = forecast.daily.map { it.toCached() },
            airQuality = forecast.airQuality?.toCached(),
        )
        return ForecastEntity(
            placeId = forecast.placeId,
            model = forecast.model.name,
            fetchedAtEpochMillis = forecast.fetchedAtEpochMillis,
            timezone = forecast.timezone,
            utcOffsetSeconds = forecast.utcOffsetSeconds,
            payloadJson = json.encodeToString(payload),
        )
    }

    fun toDomain(entity: ForecastEntity): WeatherForecast? {
        val model = WeatherModel.entries.firstOrNull { it.name == entity.model }
            ?: WeatherModel.AUTO
        val payload = try {
            json.decodeFromString<CachedForecastPayload>(entity.payloadJson)
        } catch (_: Exception) {
            return null
        }
        return WeatherForecast(
            placeId = entity.placeId,
            model = model,
            fetchedAtEpochMillis = entity.fetchedAtEpochMillis,
            timezone = entity.timezone,
            utcOffsetSeconds = entity.utcOffsetSeconds,
            current = payload.current?.toDomain(),
            hourly = payload.hourly.map { it.toDomain() },
            daily = payload.daily.map { it.toDomain() },
            airQuality = payload.airQuality?.toDomain(),
        )
    }
}

@Serializable
private data class CachedForecastPayload(
    val current: CachedCurrentWeather? = null,
    val hourly: List<CachedHourlyWeather> = emptyList(),
    val daily: List<CachedDailyWeather> = emptyList(),
    val airQuality: CachedAirQuality? = null,
)

@Serializable
private data class CachedCurrentWeather(
    val epochSeconds: Long,
    val temperatureC: Double? = null,
    val apparentTemperatureC: Double? = null,
    val relativeHumidityPercent: Int? = null,
    val isDay: Boolean? = null,
    val precipitationMm: Double? = null,
    val weatherCode: Int? = null,
    val pressureMslHpa: Double? = null,
    val windSpeedKmh: Double? = null,
    val windDirectionDegrees: Int? = null,
    val windGustsKmh: Double? = null,
    val dewPointC: Double? = null,
    val visibilityMeters: Double? = null,
    val uvIndex: Double? = null,
)

@Serializable
private data class CachedHourlyWeather(
    val epochSeconds: Long,
    val temperatureC: Double? = null,
    val relativeHumidityPercent: Int? = null,
    val dewPointC: Double? = null,
    val apparentTemperatureC: Double? = null,
    val precipitationProbabilityPercent: Int? = null,
    val precipitationMm: Double? = null,
    val weatherCode: Int? = null,
    val pressureMslHpa: Double? = null,
    val visibilityMeters: Double? = null,
    val windSpeedKmh: Double? = null,
    val windDirectionDegrees: Int? = null,
    val windGustsKmh: Double? = null,
    val uvIndex: Double? = null,
    val isDay: Boolean? = null,
)

@Serializable
private data class CachedDailyWeather(
    val dateIso: String,
    val weatherCode: Int? = null,
    val temperatureMaxC: Double? = null,
    val temperatureMinC: Double? = null,
    val sunriseEpochSeconds: Long? = null,
    val sunsetEpochSeconds: Long? = null,
    val uvIndexMax: Double? = null,
    val precipitationSumMm: Double? = null,
    val precipitationProbabilityMaxPercent: Int? = null,
    val windSpeedMaxKmh: Double? = null,
    val windGustsMaxKmh: Double? = null,
)

@Serializable
private data class CachedAirQuality(
    val current: CachedCurrentAirQuality? = null,
    val hourly: List<CachedHourlyAirQuality> = emptyList(),
)

@Serializable
private data class CachedCurrentAirQuality(
    val epochSeconds: Long,
    val europeanAqi: Int? = null,
    val usAqi: Int? = null,
    val pm10: Double? = null,
    val pm25: Double? = null,
    val carbonMonoxide: Double? = null,
    val nitrogenDioxide: Double? = null,
    val sulphurDioxide: Double? = null,
    val ozone: Double? = null,
    val pollen: CachedPollenLevels = CachedPollenLevels(),
)

@Serializable
private data class CachedHourlyAirQuality(
    val epochSeconds: Long,
    val europeanAqi: Int? = null,
    val usAqi: Int? = null,
    val pm10: Double? = null,
    val pm25: Double? = null,
    val nitrogenDioxide: Double? = null,
    val ozone: Double? = null,
    val pollen: CachedPollenLevels = CachedPollenLevels(),
)

@Serializable
private data class CachedPollenLevels(
    val alder: Double? = null,
    val birch: Double? = null,
    val grass: Double? = null,
    val mugwort: Double? = null,
    val olive: Double? = null,
    val ragweed: Double? = null,
)

private fun CurrentWeather.toCached() = CachedCurrentWeather(
    epochSeconds = epochSeconds,
    temperatureC = temperatureC,
    apparentTemperatureC = apparentTemperatureC,
    relativeHumidityPercent = relativeHumidityPercent,
    isDay = isDay,
    precipitationMm = precipitationMm,
    weatherCode = weatherCode,
    pressureMslHpa = pressureMslHpa,
    windSpeedKmh = windSpeedKmh,
    windDirectionDegrees = windDirectionDegrees,
    windGustsKmh = windGustsKmh,
    dewPointC = dewPointC,
    visibilityMeters = visibilityMeters,
    uvIndex = uvIndex,
)

private fun CachedCurrentWeather.toDomain() = CurrentWeather(
    epochSeconds = epochSeconds,
    temperatureC = temperatureC,
    apparentTemperatureC = apparentTemperatureC,
    relativeHumidityPercent = relativeHumidityPercent,
    isDay = isDay,
    precipitationMm = precipitationMm,
    weatherCode = weatherCode,
    pressureMslHpa = pressureMslHpa,
    windSpeedKmh = windSpeedKmh,
    windDirectionDegrees = windDirectionDegrees,
    windGustsKmh = windGustsKmh,
    dewPointC = dewPointC,
    visibilityMeters = visibilityMeters,
    uvIndex = uvIndex,
)

private fun HourlyWeather.toCached() = CachedHourlyWeather(
    epochSeconds = epochSeconds,
    temperatureC = temperatureC,
    relativeHumidityPercent = relativeHumidityPercent,
    dewPointC = dewPointC,
    apparentTemperatureC = apparentTemperatureC,
    precipitationProbabilityPercent = precipitationProbabilityPercent,
    precipitationMm = precipitationMm,
    weatherCode = weatherCode,
    pressureMslHpa = pressureMslHpa,
    visibilityMeters = visibilityMeters,
    windSpeedKmh = windSpeedKmh,
    windDirectionDegrees = windDirectionDegrees,
    windGustsKmh = windGustsKmh,
    uvIndex = uvIndex,
    isDay = isDay,
)

private fun CachedHourlyWeather.toDomain() = HourlyWeather(
    epochSeconds = epochSeconds,
    temperatureC = temperatureC,
    relativeHumidityPercent = relativeHumidityPercent,
    dewPointC = dewPointC,
    apparentTemperatureC = apparentTemperatureC,
    precipitationProbabilityPercent = precipitationProbabilityPercent,
    precipitationMm = precipitationMm,
    weatherCode = weatherCode,
    pressureMslHpa = pressureMslHpa,
    visibilityMeters = visibilityMeters,
    windSpeedKmh = windSpeedKmh,
    windDirectionDegrees = windDirectionDegrees,
    windGustsKmh = windGustsKmh,
    uvIndex = uvIndex,
    isDay = isDay,
)

private fun DailyWeather.toCached() = CachedDailyWeather(
    dateIso = dateIso,
    weatherCode = weatherCode,
    temperatureMaxC = temperatureMaxC,
    temperatureMinC = temperatureMinC,
    sunriseEpochSeconds = sunriseEpochSeconds,
    sunsetEpochSeconds = sunsetEpochSeconds,
    uvIndexMax = uvIndexMax,
    precipitationSumMm = precipitationSumMm,
    precipitationProbabilityMaxPercent = precipitationProbabilityMaxPercent,
    windSpeedMaxKmh = windSpeedMaxKmh,
    windGustsMaxKmh = windGustsMaxKmh,
)

private fun CachedDailyWeather.toDomain() = DailyWeather(
    dateIso = dateIso,
    weatherCode = weatherCode,
    temperatureMaxC = temperatureMaxC,
    temperatureMinC = temperatureMinC,
    sunriseEpochSeconds = sunriseEpochSeconds,
    sunsetEpochSeconds = sunsetEpochSeconds,
    uvIndexMax = uvIndexMax,
    precipitationSumMm = precipitationSumMm,
    precipitationProbabilityMaxPercent = precipitationProbabilityMaxPercent,
    windSpeedMaxKmh = windSpeedMaxKmh,
    windGustsMaxKmh = windGustsMaxKmh,
)

private fun AirQuality.toCached() = CachedAirQuality(
    current = current?.toCached(),
    hourly = hourly.map { it.toCached() },
)

private fun CachedAirQuality.toDomain() = AirQuality(
    current = current?.toDomain(),
    hourly = hourly.map { it.toDomain() },
)

private fun CurrentAirQuality.toCached() = CachedCurrentAirQuality(
    epochSeconds = epochSeconds,
    europeanAqi = europeanAqi,
    usAqi = usAqi,
    pm10 = pm10,
    pm25 = pm25,
    carbonMonoxide = carbonMonoxide,
    nitrogenDioxide = nitrogenDioxide,
    sulphurDioxide = sulphurDioxide,
    ozone = ozone,
    pollen = pollen.toCached(),
)

private fun CachedCurrentAirQuality.toDomain() = CurrentAirQuality(
    epochSeconds = epochSeconds,
    europeanAqi = europeanAqi,
    usAqi = usAqi,
    pm10 = pm10,
    pm25 = pm25,
    carbonMonoxide = carbonMonoxide,
    nitrogenDioxide = nitrogenDioxide,
    sulphurDioxide = sulphurDioxide,
    ozone = ozone,
    pollen = pollen.toDomain(),
)

private fun HourlyAirQuality.toCached() = CachedHourlyAirQuality(
    epochSeconds = epochSeconds,
    europeanAqi = europeanAqi,
    usAqi = usAqi,
    pm10 = pm10,
    pm25 = pm25,
    nitrogenDioxide = nitrogenDioxide,
    ozone = ozone,
    pollen = pollen.toCached(),
)

private fun CachedHourlyAirQuality.toDomain() = HourlyAirQuality(
    epochSeconds = epochSeconds,
    europeanAqi = europeanAqi,
    usAqi = usAqi,
    pm10 = pm10,
    pm25 = pm25,
    nitrogenDioxide = nitrogenDioxide,
    ozone = ozone,
    pollen = pollen.toDomain(),
)

private fun PollenLevels.toCached() = CachedPollenLevels(
    alder = alder,
    birch = birch,
    grass = grass,
    mugwort = mugwort,
    olive = olive,
    ragweed = ragweed,
)

private fun CachedPollenLevels.toDomain() = PollenLevels(
    alder = alder,
    birch = birch,
    grass = grass,
    mugwort = mugwort,
    olive = olive,
    ragweed = ragweed,
)
