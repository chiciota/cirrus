package io.github.chiciota.cirrus.ui.components

import io.github.chiciota.cirrus.R
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoForecastResponse
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoMapper
import io.github.chiciota.cirrus.domain.SummaryEngine
import io.github.chiciota.cirrus.domain.model.CurrentWeather
import io.github.chiciota.cirrus.domain.model.DailyWeather
import io.github.chiciota.cirrus.domain.model.HourlyWeather
import io.github.chiciota.cirrus.domain.model.TemperatureUnit
import io.github.chiciota.cirrus.domain.model.WeatherForecast
import io.github.chiciota.cirrus.domain.model.WeatherModel
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SummaryFormatterTest {

    private val enStrings = XmlStringsResolver(
        xmlFile = resolveResFile("src/main/res/values/strings.xml"),
        locale = Locale.ENGLISH,
    )
    private val roStrings = XmlStringsResolver(
        xmlFile = resolveResFile("src/main/res/values-ro/strings.xml"),
        locale = Locale.forLanguageTag("ro"),
    )
    private val roLocale = Locale.forLanguageTag("ro")
    private val bucharestZone = ZoneId.of("Europe/Bucharest")

    private data class Scenario(
        val name: String,
        val forecast: WeatherForecast,
        val nowEpochSeconds: Long,
        val expectedEn: String,
        val expectedRo: String,
        val unit: TemperatureUnit = TemperatureUnit.CELSIUS,
    )

    @Test
    fun allScenariosPassInEnglishAndRomanianWithinSixtyChars() {
        val scenarios = buildScenarioTable()
        assertTrue("Expected at least 25 scenarios, found ${scenarios.size}", scenarios.size >= 25)

        for (scenario in scenarios) {
            val summary = SummaryEngine.generate(scenario.forecast, scenario.nowEpochSeconds)
            val actualEn = SummaryFormatter.format(
                strings = enStrings,
                summary = summary,
                temperatureUnit = scenario.unit,
                locale = Locale.ENGLISH,
            )
            val actualRo = SummaryFormatter.format(
                strings = roStrings,
                summary = summary,
                temperatureUnit = scenario.unit,
                locale = roLocale,
            )

            assertEquals("[EN] ${scenario.name}", scenario.expectedEn, actualEn)
            assertEquals("[RO] ${scenario.name}", scenario.expectedRo, actualRo)
            assertTrue(
                "[EN] '${actualEn}' exceeds 60 chars (${actualEn.length}) in ${scenario.name}",
                actualEn.length <= MAX_SUMMARY_LENGTH,
            )
            assertTrue(
                "[RO] '${actualRo}' exceeds 60 chars (${actualRo.length}) in ${scenario.name}",
                actualRo.length <= MAX_SUMMARY_LENGTH,
            )
        }
    }

    @Test
    fun realBucharestAutoFixtureProducesConciseBilingualSummary() {
        val json = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            explicitNulls = false
        }
        val raw = requireNotNull(
            javaClass.classLoader?.getResourceAsStream("fixtures/forecast_bucharest_auto.json"),
        ).bufferedReader().use { it.readText() }
        val response = json.decodeFromString<OpenMeteoForecastResponse>(raw)
        val forecast = OpenMeteoMapper.toDomainForecast(
            response = response,
            placeId = 1L,
            model = WeatherModel.AUTO,
            fetchedAtEpochMillis = 0L,
        )

        val now = forecast.current!!.epochSeconds
        val summary = SummaryEngine.generate(forecast, now)
        val en = SummaryFormatter.format(enStrings, summary, TemperatureUnit.CELSIUS, Locale.ENGLISH)
        val ro = SummaryFormatter.format(roStrings, summary, TemperatureUnit.CELSIUS, roLocale)

        assertTrue(en.isNotBlank() && en.length <= MAX_SUMMARY_LENGTH)
        assertTrue(ro.isNotBlank() && ro.length <= MAX_SUMMARY_LENGTH)
        // Current Bucharest fixture has weatherCode=45 (fog) at 20:45 -> fog active now.
        assertTrue("Expected fog in EN summary: $en", en.startsWith("Fog now"))
        assertTrue("Expected ceață in RO summary: $ro", ro.startsWith("Ceață acum"))
    }

    @Test
    fun englishAndRomanianStringResourcesHaveExactKeyParity() {
        val enKeys = enStrings.keys
        val roKeys = roStrings.keys
        assertEquals("Missing Romanian translations", emptySet<String>(), enKeys - roKeys)
        assertEquals("Extra Romanian keys missing in English", emptySet<String>(), roKeys - enKeys)
    }

    private fun buildScenarioTable(): List<Scenario> {
        val morning = epoch(2026, 6, 15, 7, 20)
        val afternoon = epoch(2026, 6, 15, 17, 59)
        val evening = epoch(2026, 6, 15, 18, 0)
        val lateEvening = epoch(2026, 6, 15, 21, 15)

        return listOf(
            // 1. Exact required example from PLAN.md
            Scenario(
                name = "1. Plan example: 4C colder than yesterday, rain after 17:00",
                forecast = forecast(
                    yesterdayMax = 24.0,
                    todayMax = 20.0,
                    tomorrowMax = 21.0,
                    overrides = mapOf(17 to rain(17)),
                ),
                nowEpochSeconds = morning,
                expectedEn = "4°C cooler than yesterday, rain after 17:00",
                expectedRo = "Cu 4°C mai rece ca ieri, plouă după 17:00",
            ),
            // 2. Warmer than yesterday, no rain
            Scenario(
                name = "2. 3C warmer than yesterday, no rain",
                forecast = forecast(yesterdayMax = 18.0, todayMax = 21.0, tomorrowMax = 21.0),
                nowEpochSeconds = morning,
                expectedEn = "3°C warmer than yesterday, no rain",
                expectedRo = "Cu 3°C mai cald ca ieri, fără ploaie",
            ),
            // 3. Difference < 2C (+1.9C) -> Like yesterday
            Scenario(
                name = "3. Slightly warmer (+1.9C) counts as like yesterday",
                forecast = forecast(yesterdayMax = 20.0, todayMax = 21.9, tomorrowMax = 21.0),
                nowEpochSeconds = morning,
                expectedEn = "Like yesterday, no rain",
                expectedRo = "Ca ieri, fără ploaie",
            ),
            // 4. Difference < 2C (-1.5C) -> Like yesterday
            Scenario(
                name = "4. Slightly colder (-1.5C) counts as like yesterday",
                forecast = forecast(yesterdayMax = 20.0, todayMax = 18.5, tomorrowMax = 21.0),
                nowEpochSeconds = morning,
                expectedEn = "Like yesterday, no rain",
                expectedRo = "Ca ieri, fără ploaie",
            ),
            // 5. Exact 2C colder boundary
            Scenario(
                name = "5. Exact 2C colder boundary",
                forecast = forecast(yesterdayMax = 20.0, todayMax = 18.0, tomorrowMax = 20.0),
                nowEpochSeconds = morning,
                expectedEn = "2°C cooler than yesterday, no rain",
                expectedRo = "Cu 2°C mai rece ca ieri, fără ploaie",
            ),
            // 6. Exact 2C warmer boundary
            Scenario(
                name = "6. Exact 2C warmer boundary",
                forecast = forecast(yesterdayMax = 20.0, todayMax = 22.0, tomorrowMax = 20.0),
                nowEpochSeconds = morning,
                expectedEn = "2°C warmer than yesterday, no rain",
                expectedRo = "Cu 2°C mai cald ca ieri, fără ploaie",
            ),
            // 7. 17:59 still compares today vs yesterday
            Scenario(
                name = "7. At 17:59 still compares today vs yesterday",
                forecast = forecast(yesterdayMax = 15.0, todayMax = 20.0, tomorrowMax = 14.0),
                nowEpochSeconds = afternoon,
                expectedEn = "5°C warmer than yesterday, no rain",
                expectedRo = "Cu 5°C mai cald ca ieri, fără ploaie",
            ),
            // 8. 18:00 switches to tomorrow vs today (colder)
            Scenario(
                name = "8. At 18:00 switches to tomorrow vs today (colder)",
                forecast = forecast(yesterdayMax = 15.0, todayMax = 25.0, tomorrowMax = 20.0),
                nowEpochSeconds = evening,
                expectedEn = "5°C cooler tomorrow, no rain",
                expectedRo = "Mâine cu 5°C mai rece, fără ploaie",
            ),
            // 9. Evening: tomorrow warmer
            Scenario(
                name = "9. Evening: tomorrow warmer",
                forecast = forecast(yesterdayMax = 20.0, todayMax = 18.0, tomorrowMax = 22.0),
                nowEpochSeconds = lateEvening,
                expectedEn = "4°C warmer tomorrow, no rain",
                expectedRo = "Mâine cu 4°C mai cald, fără ploaie",
            ),
            // 10. Evening: tomorrow like today + overnight frost
            Scenario(
                name = "10. Evening: tomorrow like today, frost after 03:00",
                forecast = forecast(
                    yesterdayMax = 6.0,
                    todayMax = 5.0,
                    tomorrowMax = 6.0,
                    overrides = mapOf(27 to hour(27).copy(temperatureC = -1.5)),
                ),
                nowEpochSeconds = lateEvening,
                expectedEn = "Tomorrow like today, frost after 03:00",
                expectedRo = "Mâine ca azi, îngheț după 03:00",
            ),
            // 11. Already raining now, stops at 11:00
            Scenario(
                name = "11. Already raining now, stops at 11:00",
                forecast = forecast(
                    yesterdayMax = 22.0,
                    todayMax = 18.0,
                    tomorrowMax = 20.0,
                    current = current(morning, weatherCode = 61, precipMm = 0.7),
                    overrides = mapOf(7 to rain(7), 8 to rain(8), 9 to rain(9), 10 to rain(10)),
                ),
                nowEpochSeconds = morning,
                expectedEn = "Rain stops at 11:00, 4°C cooler than yesterday",
                expectedRo = "Ploaia se oprește la 11:00, cu 4°C mai rece ca ieri",
            ),
            // 12. Already raining via current hour slot (current == null), stops at 09:00
            Scenario(
                name = "12. Ongoing rain detected from current hour slot stops at 09:00",
                forecast = forecast(
                    yesterdayMax = 20.0,
                    todayMax = 20.0,
                    tomorrowMax = 20.0,
                    overrides = mapOf(7 to rain(7), 8 to rain(8)),
                ),
                nowEpochSeconds = morning,
                expectedEn = "Rain stops at 09:00, same temperature as yesterday",
                expectedRo = "Ploaia se oprește la 09:00, temperatură ca ieri",
            ),
            // 13. Continuous rain for entire 18h window
            Scenario(
                name = "13. Continuous rain for all 18 hours",
                forecast = forecast(
                    yesterdayMax = 20.0,
                    todayMax = 16.0,
                    tomorrowMax = 18.0,
                    current = current(morning, weatherCode = 63, precipMm = 1.4),
                    overrides = (7..26).associateWith { rain(it) },
                ),
                nowEpochSeconds = morning,
                expectedEn = "Rain continues, 4°C cooler than yesterday",
                expectedRo = "Plouă în continuare, cu 4°C mai rece ca ieri",
            ),
            // 14. Exact rain threshold pass (50% and 0.2mm)
            Scenario(
                name = "14. Exact rain threshold (50% and 0.2 mm/h) triggers rain",
                forecast = forecast(
                    yesterdayMax = 20.0,
                    todayMax = 20.0,
                    tomorrowMax = 20.0,
                    overrides = mapOf(14 to hour(14).copy(weatherCode = 61, precipitationMm = 0.2, precipitationProbabilityPercent = 50)),
                ),
                nowEpochSeconds = morning,
                expectedEn = "Like yesterday, rain after 14:00",
                expectedRo = "Ca ieri, plouă după 14:00",
            ),
            // 15. Below 50% rain probability ignored
            Scenario(
                name = "15. Rain below 50% probability is ignored",
                forecast = forecast(
                    yesterdayMax = 20.0,
                    todayMax = 20.0,
                    tomorrowMax = 20.0,
                    overrides = mapOf(14 to hour(14).copy(weatherCode = 61, precipitationMm = 1.0, precipitationProbabilityPercent = 49)),
                ),
                nowEpochSeconds = morning,
                expectedEn = "Like yesterday, no rain",
                expectedRo = "Ca ieri, fără ploaie",
            ),
            // 16. Below 0.2mm rain amount ignored
            Scenario(
                name = "16. Rain below 0.2 mm/h is ignored",
                forecast = forecast(
                    yesterdayMax = 20.0,
                    todayMax = 20.0,
                    tomorrowMax = 20.0,
                    overrides = mapOf(14 to hour(14).copy(weatherCode = 51, precipitationMm = 0.15, precipitationProbabilityPercent = 85)),
                ),
                nowEpochSeconds = morning,
                expectedEn = "Like yesterday, no rain",
                expectedRo = "Ca ieri, fără ploaie",
            ),
            // 17. Thunderstorm beats earlier rain
            Scenario(
                name = "17. Thunderstorm beats earlier rain",
                forecast = forecast(
                    yesterdayMax = 26.0,
                    todayMax = 30.0,
                    tomorrowMax = 25.0,
                    overrides = mapOf(
                        11 to rain(11),
                        16 to hour(16).copy(weatherCode = 95, precipitationMm = 4.0, precipitationProbabilityPercent = 80),
                    ),
                ),
                nowEpochSeconds = morning,
                expectedEn = "Storms after 16:00, 4°C warmer than yesterday",
                expectedRo = "Furtună după 16:00, cu 4°C mai cald ca ieri",
            ),
            // 18. Thunderstorm active right now
            Scenario(
                name = "18. Active thunderstorm now",
                forecast = forecast(
                    yesterdayMax = 28.0,
                    todayMax = 28.0,
                    tomorrowMax = 25.0,
                    current = current(morning, weatherCode = 96, precipMm = 5.0),
                ),
                nowEpochSeconds = morning,
                expectedEn = "Storms now, same temperature as yesterday",
                expectedRo = "Furtună acum, temperatură ca ieri",
            ),
            // 19. Freezing rain (polei) beats snow
            Scenario(
                name = "19. Freezing rain beats earlier snow",
                forecast = forecast(
                    yesterdayMax = 2.0,
                    todayMax = -1.0,
                    tomorrowMax = 0.0,
                    overrides = mapOf(
                        10 to snow(10),
                        15 to hour(15).copy(weatherCode = 66, precipitationMm = 0.8, precipitationProbabilityPercent = 70),
                    ),
                ),
                nowEpochSeconds = morning,
                expectedEn = "Freezing rain after 15:00, 3°C cooler than yesterday",
                expectedRo = "Polei după 15:00, cu 3°C mai rece ca ieri",
            ),
            // 20. Freezing rain active now
            Scenario(
                name = "20. Active freezing rain now",
                forecast = forecast(
                    yesterdayMax = 1.0,
                    todayMax = 0.0,
                    tomorrowMax = 0.0,
                    current = current(morning, weatherCode = 56, precipMm = 0.5),
                ),
                nowEpochSeconds = morning,
                expectedEn = "Freezing rain now, same temperature as yesterday",
                expectedRo = "Polei acum, temperatură ca ieri",
            ),
            // 21. Snow beats rain
            Scenario(
                name = "21. Snow beats earlier rain",
                forecast = forecast(
                    yesterdayMax = 5.0,
                    todayMax = 1.0,
                    tomorrowMax = 0.0,
                    overrides = mapOf(
                        9 to rain(9),
                        13 to snow(13),
                    ),
                ),
                nowEpochSeconds = morning,
                expectedEn = "4°C cooler than yesterday, snow after 13:00",
                expectedRo = "Cu 4°C mai rece ca ieri, ninsoare după 13:00",
            ),
            // 22. Ongoing snow stops at 12:00
            Scenario(
                name = "22. Ongoing snow stops at 12:00",
                forecast = forecast(
                    yesterdayMax = 2.0,
                    todayMax = -2.0,
                    tomorrowMax = -1.0,
                    current = current(morning, weatherCode = 73, precipMm = 0.8),
                    overrides = mapOf(7 to snow(7), 8 to snow(8), 9 to snow(9), 10 to snow(10), 11 to snow(11)),
                ),
                nowEpochSeconds = morning,
                expectedEn = "Snow stops at 12:00, 4°C cooler than yesterday",
                expectedRo = "Ninsoarea se oprește la 12:00, cu 4°C mai rece ca ieri",
            ),
            // 23. Ongoing snow continues all window
            Scenario(
                name = "23. Ongoing snow continues for all 18 hours",
                forecast = forecast(
                    yesterdayMax = 0.0,
                    todayMax = -3.0,
                    tomorrowMax = -3.0,
                    current = current(morning, weatherCode = 75, precipMm = 1.2),
                    overrides = (7..26).associateWith { snow(it) },
                ),
                nowEpochSeconds = morning,
                expectedEn = "Snow continues, 3°C cooler than yesterday",
                expectedRo = "Ninge în continuare, cu 3°C mai rece ca ieri",
            ),
            // 24. Strong wind (gusts >= 55 km/h) beats fog
            Scenario(
                name = "24. Strong wind beats earlier fog",
                forecast = forecast(
                    yesterdayMax = 18.0,
                    todayMax = 18.0,
                    tomorrowMax = 17.0,
                    overrides = mapOf(
                        9 to hour(9).copy(weatherCode = 45),
                        14 to hour(14).copy(windGustsKmh = 62.0),
                    ),
                ),
                nowEpochSeconds = morning,
                expectedEn = "Like yesterday, strong wind after 14:00",
                expectedRo = "Ca ieri, vânt puternic după 14:00",
            ),
            // 25. Ongoing strong wind now
            Scenario(
                name = "25. Strong wind active now",
                forecast = forecast(
                    yesterdayMax = 14.0,
                    todayMax = 18.0,
                    tomorrowMax = 18.0,
                    current = current(morning, weatherCode = 3, precipMm = 0.0).copy(windSpeedKmh = 44.0),
                ),
                nowEpochSeconds = morning,
                expectedEn = "Strong wind, 4°C warmer than yesterday",
                expectedRo = "Vânt puternic, cu 4°C mai cald ca ieri",
            ),
            // 26. Fog (visibility < 1000 m) beats frost
            Scenario(
                name = "26. Fog from low visibility beats frost",
                forecast = forecast(
                    yesterdayMax = 6.0,
                    todayMax = 6.0,
                    tomorrowMax = 6.0,
                    overrides = mapOf(
                        10 to hour(10).copy(temperatureC = -1.0),
                        22 to hour(22).copy(visibilityMeters = 500.0),
                    ),
                ),
                nowEpochSeconds = morning,
                expectedEn = "Like yesterday, fog after 22:00",
                expectedRo = "Ca ieri, ceață după 22:00",
            ),
            // 27. Frost now beats high UV later
            Scenario(
                name = "27. Frost now beats high UV later",
                forecast = forecast(
                    yesterdayMax = 8.0,
                    todayMax = 5.0,
                    tomorrowMax = 6.0,
                    current = current(morning, weatherCode = 0, precipMm = 0.0).copy(temperatureC = -2.0),
                    overrides = mapOf(13 to hour(13).copy(uvIndex = 7.0)),
                ),
                nowEpochSeconds = morning,
                expectedEn = "Frost now, 3°C cooler than yesterday",
                expectedRo = "Îngheț acum, cu 3°C mai rece ca ieri",
            ),
            // 28. High UV after 12:00
            Scenario(
                name = "28. High UV after 12:00 on clear hot day",
                forecast = forecast(
                    yesterdayMax = 28.0,
                    todayMax = 32.0,
                    tomorrowMax = 33.0,
                    overrides = mapOf(12 to hour(12).copy(uvIndex = 7.5)),
                ),
                nowEpochSeconds = morning,
                expectedEn = "4°C warmer than yesterday, high UV after 12:00",
                expectedRo = "Cu 4°C mai cald ca ieri, UV ridicat după 12:00",
            ),
            // 29. Missing comparison data -> capitalized event only
            Scenario(
                name = "29. Missing yesterday data shows capitalized event only",
                forecast = forecast(
                    yesterdayMax = null,
                    todayMax = 20.0,
                    tomorrowMax = 21.0,
                    overrides = mapOf(15 to rain(15)),
                ),
                nowEpochSeconds = morning,
                expectedEn = "Rain after 15:00",
                expectedRo = "Plouă după 15:00",
            ),
            // 30. Large 2-digit temperature swing + longest event still <= 60 chars
            Scenario(
                name = "30. 12C colder swing with freezing rain stays within 60 chars",
                forecast = forecast(
                    yesterdayMax = 14.0,
                    todayMax = 2.0,
                    tomorrowMax = 1.0,
                    overrides = mapOf(19 to hour(19).copy(weatherCode = 67)),
                ),
                nowEpochSeconds = morning,
                expectedEn = "Freezing rain after 19:00, 12°C cooler than yesterday",
                expectedRo = "Polei după 19:00, cu 12°C mai rece ca ieri",
            ),
            // 31. Fahrenheit unit conversion (4C delta -> 7F delta)
            Scenario(
                name = "31. Fahrenheit unit converts delta cleanly",
                forecast = forecast(
                    yesterdayMax = 24.0,
                    todayMax = 20.0,
                    tomorrowMax = 21.0,
                    overrides = mapOf(17 to rain(17)),
                ),
                nowEpochSeconds = morning,
                expectedEn = "7°F cooler than yesterday, rain after 17:00",
                expectedRo = "Cu 7°F mai rece ca ieri, plouă după 17:00",
                unit = TemperatureUnit.FAHRENHEIT,
            ),
            // 32. Event outside 18-hour horizon ignored
            Scenario(
                name = "32. Rain at +19h outside 18h horizon ignored",
                forecast = forecast(
                    yesterdayMax = 20.0,
                    todayMax = 20.0,
                    tomorrowMax = 20.0,
                    overrides = mapOf(26 to rain(26)),
                ),
                nowEpochSeconds = morning,
                expectedEn = "Like yesterday, no rain",
                expectedRo = "Ca ieri, fără ploaie",
            ),
            // 33. What is dangerous right now comes before the temperature of tomorrow
            Scenario(
                name = "33. Evening: freezing rain now, tomorrow warmer",
                forecast = forecast(
                    yesterdayMax = 0.0,
                    todayMax = 0.0,
                    tomorrowMax = 3.0,
                    current = current(lateEvening, weatherCode = 66, precipMm = 0.6),
                ),
                nowEpochSeconds = lateEvening,
                expectedEn = "Freezing rain now, 3°C warmer tomorrow",
                expectedRo = "Polei acum, mâine cu 3°C mai cald",
            ),
            // 34. The longest pair that starts with an event
            Scenario(
                name = "34. Evening: snow all night, tomorrow the same temperature",
                forecast = forecast(
                    yesterdayMax = -2.0,
                    todayMax = -2.0,
                    tomorrowMax = -2.0,
                    current = current(lateEvening, weatherCode = 73, precipMm = 0.8),
                    overrides = (21..29).associateWith { snow(it) },
                ),
                nowEpochSeconds = lateEvening,
                expectedEn = "Snow stops at 06:00, same temperature tomorrow",
                expectedRo = "Ninsoarea se oprește la 06:00, mâine aceeași temperatură",
            ),
        )
    }

    private fun epoch(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, bucharestZone).toEpochSecond()

    private fun forecast(
        yesterdayMax: Double?,
        todayMax: Double?,
        tomorrowMax: Double?,
        current: CurrentWeather? = null,
        overrides: Map<Int, HourlyWeather> = emptyMap(),
    ): WeatherForecast {
        val hours = (0..35).map { offset -> overrides[offset] ?: hour(offset) }
        return WeatherForecast(
            placeId = 1L,
            model = WeatherModel.AUTO,
            fetchedAtEpochMillis = 0L,
            timezone = "Europe/Bucharest",
            utcOffsetSeconds = 10_800,
            current = current,
            hourly = hours,
            daily = listOf(
                daily("2026-06-14", yesterdayMax),
                daily("2026-06-15", todayMax),
                daily("2026-06-16", tomorrowMax),
            ),
        )
    }

    private fun daily(dateIso: String, max: Double?) = DailyWeather(
        dateIso = dateIso,
        weatherCode = 1,
        temperatureMaxC = max,
        temperatureMinC = max?.minus(7.0),
        sunriseEpochSeconds = null,
        sunsetEpochSeconds = null,
        uvIndexMax = 4.0,
        precipitationSumMm = 0.0,
        precipitationProbabilityMaxPercent = 10,
        windSpeedMaxKmh = 10.0,
        windGustsMaxKmh = 18.0,
    )

    private fun hour(hourOffsetFromDayStart: Int): HourlyWeather {
        val dayStart = epoch(2026, 6, 15, 0, 0)
        return HourlyWeather(
            epochSeconds = dayStart + hourOffsetFromDayStart * 3_600L,
            temperatureC = 18.0,
            relativeHumidityPercent = 55,
            dewPointC = 9.0,
            apparentTemperatureC = 18.0,
            precipitationProbabilityPercent = 10,
            precipitationMm = 0.0,
            weatherCode = 1,
            pressureMslHpa = 1016.0,
            visibilityMeters = 15_000.0,
            windSpeedKmh = 10.0,
            windDirectionDegrees = 180,
            windGustsKmh = 18.0,
            uvIndex = 3.0,
            isDay = true,
        )
    }

    private fun rain(hourOffset: Int) = hour(hourOffset).copy(
        weatherCode = 61,
        precipitationMm = 1.0,
        precipitationProbabilityPercent = 70,
    )

    private fun snow(hourOffset: Int) = hour(hourOffset).copy(
        weatherCode = 73,
        temperatureC = -1.0,
        precipitationMm = 0.8,
        precipitationProbabilityPercent = 75,
    )

    private fun current(epochSeconds: Long, weatherCode: Int, precipMm: Double) = CurrentWeather(
        epochSeconds = epochSeconds,
        temperatureC = 16.0,
        apparentTemperatureC = 15.0,
        relativeHumidityPercent = 80,
        isDay = true,
        precipitationMm = precipMm,
        weatherCode = weatherCode,
        pressureMslHpa = 1012.0,
        windSpeedKmh = 12.0,
        windDirectionDegrees = 180,
        windGustsKmh = 20.0,
    )

    private fun resolveResFile(relativePath: String): File {
        val direct = File(relativePath)
        if (direct.exists()) return direct
        val fromRoot = File("app", relativePath)
        require(fromRoot.exists()) { "Could not locate $relativePath from ${File(".").absolutePath}" }
        return fromRoot
    }

    private class XmlStringsResolver(
        xmlFile: File,
        private val locale: Locale,
    ) : StringResolver {

        private val idToName: Map<Int, String> = R.string::class.java.fields
            .filter { it.type == Int::class.javaPrimitiveType }
            .associate { field -> field.getInt(null) to field.name }

        private val nameToTemplate: Map<String, String> = parseXmlStrings(xmlFile)

        val keys: Set<String> get() = nameToTemplate.keys

        override fun getString(resId: Int, vararg formatArgs: Any): String {
            val name = requireNotNull(idToName[resId]) { "Unknown R.string id: $resId" }
            val template = requireNotNull(nameToTemplate[name]) { "Missing XML string '$name'" }
            return if (formatArgs.isEmpty()) {
                template
            } else {
                String.format(locale, template, *formatArgs)
            }
        }

        private fun parseXmlStrings(file: File): Map<String, String> {
            val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
            val nodes = doc.getElementsByTagName("string")
            val result = LinkedHashMap<String, String>(nodes.length)
            for (i in 0 until nodes.length) {
                val item = nodes.item(i)
                val name = item.attributes?.getNamedItem("name")?.nodeValue ?: continue
                result[name] = item.textContent
            }
            return result
        }
    }

    private companion object {
        const val MAX_SUMMARY_LENGTH = 60
    }
}
