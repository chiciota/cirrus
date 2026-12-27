package io.github.chiciota.cirrus.data.remote.openmeteo

import io.github.chiciota.cirrus.domain.ForecastSupplement
import io.github.chiciota.cirrus.domain.ForecastSupplementer
import io.github.chiciota.cirrus.domain.model.AirQuality
import io.github.chiciota.cirrus.domain.model.CurrentAirQuality
import io.github.chiciota.cirrus.domain.model.CurrentWeather
import io.github.chiciota.cirrus.domain.model.DailyWeather
import io.github.chiciota.cirrus.domain.model.GeocodingPlace
import io.github.chiciota.cirrus.domain.model.HourlyAirQuality
import io.github.chiciota.cirrus.domain.model.HourlyWeather
import io.github.chiciota.cirrus.domain.model.PollenLevels
import io.github.chiciota.cirrus.domain.model.WeatherForecast
import io.github.chiciota.cirrus.domain.model.WeatherModel

object OpenMeteoMapper {

    fun toDomainForecast(
        response: OpenMeteoForecastResponse,
        placeId: Long,
        model: WeatherModel,
        fetchedAtEpochMillis: Long,
    ): WeatherForecast {
        val offsetSeconds = response.utcOffsetSeconds
        val hourly = mapHourly(response.hourly, offsetSeconds)
        val daily = mapDaily(response.daily, offsetSeconds)
        val current = mapCurrent(response.current, hourly, offsetSeconds)

        return WeatherForecast(
            placeId = placeId,
            model = model,
            fetchedAtEpochMillis = fetchedAtEpochMillis,
            timezone = response.timezone.ifBlank { "UTC" },
            utcOffsetSeconds = offsetSeconds,
            current = current,
            hourly = hourly,
            daily = daily,
            airQuality = null,
        )
    }

    fun toForecastSupplement(response: OpenMeteoForecastResponse): ForecastSupplement {
        val offsetSeconds = response.utcOffsetSeconds
        val hourlyUv = LinkedHashMap<Long, Double>()
        val hourlyVisibility = LinkedHashMap<Long, Double>()
        response.hourly?.let { dto ->
            dto.time.forEachIndexed { index, isoTime ->
                val epoch = OpenMeteoTimeParser.parseToEpochSeconds(isoTime, offsetSeconds)
                    ?: return@forEachIndexed
                dto.uvIndex.getOrNull(index)?.let { hourlyUv[epoch] = it }
                dto.visibility.getOrNull(index)?.let { hourlyVisibility[epoch] = it }
            }
        }

        val dailyUvMax = LinkedHashMap<String, Double>()
        response.daily?.let { dto ->
            dto.time.forEachIndexed { index, dateIso ->
                if (dateIso.isBlank()) return@forEachIndexed
                dto.uvIndexMax.getOrNull(index)?.let { dailyUvMax[dateIso] = it }
            }
        }

        return ForecastSupplement(
            hourlyUvByEpochSeconds = hourlyUv,
            hourlyVisibilityByEpochSeconds = hourlyVisibility,
            dailyUvMaxByDateIso = dailyUvMax,
        )
    }

    fun toDomainAirQuality(response: OpenMeteoAirQualityResponse): AirQuality? {
        val offsetSeconds = response.utcOffsetSeconds
        val current = response.current?.let { dto ->
            val epoch = OpenMeteoTimeParser.parseToEpochSeconds(dto.time, offsetSeconds)
                ?: return@let null
            val pollen = PollenLevels(
                alder = dto.alderPollen,
                birch = dto.birchPollen,
                grass = dto.grassPollen,
                mugwort = dto.mugwortPollen,
                olive = dto.olivePollen,
                ragweed = dto.ragweedPollen,
            )
            val hasAnyValue = dto.europeanAqi != null ||
                dto.usAqi != null ||
                dto.pm10 != null ||
                dto.pm25 != null ||
                dto.carbonMonoxide != null ||
                dto.nitrogenDioxide != null ||
                dto.sulphurDioxide != null ||
                dto.ozone != null ||
                pollen.hasAnyData()
            if (!hasAnyValue) return@let null

            CurrentAirQuality(
                epochSeconds = epoch,
                europeanAqi = dto.europeanAqi,
                usAqi = dto.usAqi,
                pm10 = dto.pm10,
                pm25 = dto.pm25,
                carbonMonoxide = dto.carbonMonoxide,
                nitrogenDioxide = dto.nitrogenDioxide,
                sulphurDioxide = dto.sulphurDioxide,
                ozone = dto.ozone,
                pollen = pollen,
            )
        }

        val hourly = response.hourly?.let { dto ->
            dto.time.mapIndexedNotNull { index, isoTime ->
                val epoch = OpenMeteoTimeParser.parseToEpochSeconds(isoTime, offsetSeconds)
                    ?: return@mapIndexedNotNull null
                val pollen = PollenLevels(
                    alder = dto.alderPollen.getOrNull(index),
                    birch = dto.birchPollen.getOrNull(index),
                    grass = dto.grassPollen.getOrNull(index),
                    mugwort = dto.mugwortPollen.getOrNull(index),
                    olive = dto.olivePollen.getOrNull(index),
                    ragweed = dto.ragweedPollen.getOrNull(index),
                )
                val europeanAqi = dto.europeanAqi.getOrNull(index)
                val usAqi = dto.usAqi.getOrNull(index)
                val pm10 = dto.pm10.getOrNull(index)
                val pm25 = dto.pm25.getOrNull(index)
                val nitrogenDioxide = dto.nitrogenDioxide.getOrNull(index)
                val ozone = dto.ozone.getOrNull(index)

                val hasAnyValue = europeanAqi != null ||
                    usAqi != null ||
                    pm10 != null ||
                    pm25 != null ||
                    nitrogenDioxide != null ||
                    ozone != null ||
                    pollen.hasAnyData()
                if (!hasAnyValue) return@mapIndexedNotNull null

                HourlyAirQuality(
                    epochSeconds = epoch,
                    europeanAqi = europeanAqi,
                    usAqi = usAqi,
                    pm10 = pm10,
                    pm25 = pm25,
                    nitrogenDioxide = nitrogenDioxide,
                    ozone = ozone,
                    pollen = pollen,
                )
            }
        }.orEmpty()

        if (current == null && hourly.isEmpty()) return null
        return AirQuality(current = current, hourly = hourly)
    }

    fun toDomainGeocodingPlaces(response: OpenMeteoGeocodingResponse): List<GeocodingPlace> =
        response.results.orEmpty().map { dto ->
            GeocodingPlace(
                id = dto.id,
                name = dto.name,
                latitude = dto.latitude,
                longitude = dto.longitude,
                countryCode = dto.countryCode,
                country = dto.country,
                admin1 = dto.admin1,
                admin2 = dto.admin2,
                timezone = dto.timezone,
                population = dto.population,
            )
        }

    private fun mapCurrent(
        dto: OpenMeteoCurrentDto?,
        hourly: List<HourlyWeather>,
        utcOffsetSeconds: Int,
    ): CurrentWeather? {
        if (dto == null) return null
        val epoch = OpenMeteoTimeParser.parseToEpochSeconds(dto.time, utcOffsetSeconds)
            ?: return null
        val matchingHour = ForecastSupplementer.findClosestHourAtOrBefore(hourly, epoch)
        return CurrentWeather(
            epochSeconds = epoch,
            temperatureC = dto.temperature2m,
            apparentTemperatureC = dto.apparentTemperature,
            relativeHumidityPercent = dto.relativeHumidity2m,
            isDay = dto.isDay?.let { it == 1 },
            precipitationMm = dto.precipitation,
            weatherCode = dto.weatherCode,
            pressureMslHpa = dto.pressureMsl,
            windSpeedKmh = dto.windSpeed10m,
            windDirectionDegrees = dto.windDirection10m,
            windGustsKmh = dto.windGusts10m,
            dewPointC = matchingHour?.dewPointC,
            visibilityMeters = matchingHour?.visibilityMeters,
            uvIndex = matchingHour?.uvIndex,
        )
    }

    private fun mapHourly(
        dto: OpenMeteoHourlyDto?,
        utcOffsetSeconds: Int,
    ): List<HourlyWeather> {
        if (dto == null) return emptyList()
        return dto.time.mapIndexedNotNull { index, isoTime ->
            val epoch = OpenMeteoTimeParser.parseToEpochSeconds(isoTime, utcOffsetSeconds)
                ?: return@mapIndexedNotNull null
            val temperature = dto.temperature2m.getOrNull(index)
            val humidity = dto.relativeHumidity2m.getOrNull(index)
            val dewPoint = dto.dewPoint2m.getOrNull(index)
            val apparent = dto.apparentTemperature.getOrNull(index)
            val precipProb = dto.precipitationProbability.getOrNull(index)
            val precip = dto.precipitation.getOrNull(index)
            val weatherCode = dto.weatherCode.getOrNull(index)
            val pressure = dto.pressureMsl.getOrNull(index)
            val visibility = dto.visibility.getOrNull(index)
            val windSpeed = dto.windSpeed10m.getOrNull(index)
            val windDir = dto.windDirection10m.getOrNull(index)
            val windGusts = dto.windGusts10m.getOrNull(index)
            val uvIndex = dto.uvIndex.getOrNull(index)
            val isDay = dto.isDay.getOrNull(index)?.let { it == 1 }

            // Drop hours beyond a model's forecast horizon where only astronomical `is_day` exists.
            val hasWeatherData = temperature != null ||
                apparent != null ||
                weatherCode != null ||
                precip != null ||
                windSpeed != null ||
                humidity != null ||
                pressure != null
            if (!hasWeatherData) return@mapIndexedNotNull null

            HourlyWeather(
                epochSeconds = epoch,
                temperatureC = temperature,
                relativeHumidityPercent = humidity,
                dewPointC = dewPoint,
                apparentTemperatureC = apparent,
                precipitationProbabilityPercent = precipProb,
                precipitationMm = precip,
                weatherCode = weatherCode,
                pressureMslHpa = pressure,
                visibilityMeters = visibility,
                windSpeedKmh = windSpeed,
                windDirectionDegrees = windDir,
                windGustsKmh = windGusts,
                uvIndex = uvIndex,
                isDay = isDay,
            )
        }
    }

    private fun mapDaily(
        dto: OpenMeteoDailyDto?,
        utcOffsetSeconds: Int,
    ): List<DailyWeather> {
        if (dto == null) return emptyList()
        return dto.time.mapIndexedNotNull { index, dateIso ->
            if (dateIso.isBlank()) return@mapIndexedNotNull null
            val weatherCode = dto.weatherCode.getOrNull(index)
            val tempMax = dto.temperature2mMax.getOrNull(index)
            val tempMin = dto.temperature2mMin.getOrNull(index)
            val precipSum = dto.precipitationSum.getOrNull(index)
            val precipProbMax = dto.precipitationProbabilityMax.getOrNull(index)
            val windSpeedMax = dto.windSpeed10mMax.getOrNull(index)
            val windGustsMax = dto.windGusts10mMax.getOrNull(index)

            // Drop days beyond a model's forecast horizon (e.g. ICON days 8-10 where only sunrise/sunset exist).
            val hasWeatherData = weatherCode != null ||
                tempMax != null ||
                tempMin != null ||
                precipSum != null ||
                windSpeedMax != null
            if (!hasWeatherData) return@mapIndexedNotNull null

            DailyWeather(
                dateIso = dateIso,
                weatherCode = weatherCode,
                temperatureMaxC = tempMax,
                temperatureMinC = tempMin,
                sunriseEpochSeconds = OpenMeteoTimeParser.parseToEpochSeconds(
                    dto.sunrise.getOrNull(index),
                    utcOffsetSeconds,
                ),
                sunsetEpochSeconds = OpenMeteoTimeParser.parseToEpochSeconds(
                    dto.sunset.getOrNull(index),
                    utcOffsetSeconds,
                ),
                uvIndexMax = dto.uvIndexMax.getOrNull(index),
                precipitationSumMm = precipSum,
                precipitationProbabilityMaxPercent = precipProbMax,
                windSpeedMaxKmh = windSpeedMax,
                windGustsMaxKmh = windGustsMax,
            )
        }
    }
}
