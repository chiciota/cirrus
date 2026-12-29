package io.github.chiciota.cirrus.background

import io.github.chiciota.cirrus.background.notifications.CirrusChannel
import io.github.chiciota.cirrus.background.notifications.NotificationCenter
import io.github.chiciota.cirrus.background.notifications.NotificationContent
import io.github.chiciota.cirrus.background.notifications.NotificationContentFactory
import io.github.chiciota.cirrus.background.notifications.NotificationLogStore
import io.github.chiciota.cirrus.background.notifications.NotificationPoster
import io.github.chiciota.cirrus.background.notifications.NotificationScope
import io.github.chiciota.cirrus.data.local.AlertPayloadCodec
import io.github.chiciota.cirrus.data.local.FakeForecastDao
import io.github.chiciota.cirrus.data.local.FakePlaceDao
import io.github.chiciota.cirrus.data.local.ForecastPayloadCodec
import io.github.chiciota.cirrus.data.local.SettingsRepository
import io.github.chiciota.cirrus.data.local.SettingsRepositoryTest.InMemoryPreferencesDataStore
import io.github.chiciota.cirrus.data.local.entity.PlaceEntity
import io.github.chiciota.cirrus.data.remote.meteoalarm.FakeMeteoalarmApi
import io.github.chiciota.cirrus.data.remote.meteoalarm.InMemoryAlertFeedDao
import io.github.chiciota.cirrus.data.remote.meteoalarm.MeteoalarmFeedDto
import io.github.chiciota.cirrus.data.remote.meteoalarm.meteoalarmTestJson
import io.github.chiciota.cirrus.data.remote.meteoalarm.romaniaArchive
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoAirQualityApi
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoForecastApi
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoGeocodingApi
import io.github.chiciota.cirrus.data.repository.AlertRepository
import io.github.chiciota.cirrus.data.repository.PlaceRepository
import io.github.chiciota.cirrus.data.repository.WeatherRepository
import io.github.chiciota.cirrus.domain.CountyLocator
import io.github.chiciota.cirrus.domain.model.BackgroundSettings
import io.github.chiciota.cirrus.domain.model.HourlyWeather
import io.github.chiciota.cirrus.domain.model.PlaceAlert
import io.github.chiciota.cirrus.domain.model.ThresholdEvent
import io.github.chiciota.cirrus.domain.model.WeatherForecast
import io.github.chiciota.cirrus.domain.model.WeatherModel
import java.io.IOException
import java.lang.reflect.Proxy
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Real repositories and a real log over in-memory storage; only the screen and network are fake. */
class NotificationCenterTest {

    private val zone = ZoneId.of("Europe/Bucharest")
    private val clock = MovableClock(at("2026-12-28T12:00"))
    private val counties = CountyLocator.default()
    private val places = FakePlaceDao()
    private val forecasts = FakeForecastDao()
    private val codec = ForecastPayloadCodec(meteoalarmTestJson)
    private val settings = SettingsRepository(InMemoryPreferencesDataStore())
    private val logStorage = InMemoryPreferencesDataStore()
    private val alertsApi = FakeMeteoalarmApi()
    private val alerts = AlertRepository(
        api = alertsApi,
        dao = InMemoryAlertFeedDao(),
        codec = AlertPayloadCodec(meteoalarmTestJson),
        countyLocator = counties,
        clock = clock,
        diagnostics = {},
    )
    private val poster = RecordingPoster()

    @Test
    fun rainIsAnnouncedOnceEvenAfterTheProcessRestarts() = runTest {
        setUp(BackgroundSettings(isRainAlertOn = true))
        storeForecast(rainFrom = at("2026-12-28T17:00"), hours = 3)

        center().announceEvents()
        assertEquals(listOf("RAIN 17:00"), poster.takeSounds())

        clock.now = at("2026-12-28T13:00")
        storeForecast(rainFrom = at("2026-12-28T18:00"), hours = 3)
        center().announceEvents()

        assertEquals(emptyList<String>(), poster.takeSounds())
        assertEquals("RAIN 18:00", poster.visible.values.single().title)
    }

    @Test
    fun rainThatIsNoLongerExpectedRemovesItsNotification() = runTest {
        setUp(BackgroundSettings(isRainAlertOn = true))
        storeForecast(rainFrom = at("2026-12-28T17:00"), hours = 3)
        center().announceEvents()

        storeForecast(rainFrom = null)
        center().announceEvents()

        assertTrue(poster.visible.isEmpty())
    }

    @Test
    fun rainFoundAtNightIsAnnouncedInTheMorning() = runTest {
        setUp(BackgroundSettings(isRainAlertOn = true))
        clock.now = at("2026-12-28T23:00")
        storeForecast(rainFrom = at("2026-12-29T05:00"), hours = 6)
        center().announceEvents()
        assertEquals(emptyList<String>(), poster.takeSounds())

        clock.now = at("2026-12-29T07:00")
        storeForecast(rainFrom = at("2026-12-29T05:00"), hours = 6)
        center().announceEvents()
        // It already rains, so the event is told from the current hour on.
        assertEquals(listOf("RAIN 07:00"), poster.takeSounds())
    }

    @Test
    fun anOldForecastNeitherAnnouncesNorRemoves() = runTest {
        setUp(BackgroundSettings(isRainAlertOn = true))
        storeForecast(rainFrom = at("2026-12-28T17:00"), hours = 3)
        center().announceEvents()
        poster.takeSounds()

        storeForecast(rainFrom = null, fetchedAt = clock.now.minus(Duration.ofHours(7)))
        center().announceEvents()

        assertEquals(emptyList<String>(), poster.takeSounds())
        assertEquals(1, poster.visible.size)
    }

    @Test
    fun blockedChannelIsNotRememberedAsAnnounced() = runTest {
        setUp(BackgroundSettings(isRainAlertOn = true))
        storeForecast(rainFrom = at("2026-12-28T17:00"), hours = 3)
        poster.blocked += CirrusChannel.THRESHOLDS
        center().announceEvents()
        assertEquals(emptyList<String>(), poster.takeSounds())

        poster.blocked.clear()
        center().announceEvents()
        assertEquals(listOf("RAIN 17:00"), poster.takeSounds())
    }

    @Test
    fun redOfficialWarningIsAnnouncedAtNightButAnAlertSwitchedOffStaysSilent() = runTest {
        setUp(BackgroundSettings(isRainAlertOn = true))
        clock.now = at("2026-12-28T02:00")
        alertsApi.reply = { redWarning(onset = "2026-12-28T01:00:00+00:00", expires = "2026-12-28T19:00:00+00:00") }
        alerts.refreshIfStale()
        center().announceEvents()
        assertEquals(emptyList<String>(), poster.takeSounds())

        choose { it.copy(areOfficialWarningsOn = true) }
        center().announceEvents()
        assertEquals(listOf("OFFICIAL RED"), poster.takeSounds())
        center().announceEvents()
        assertEquals(emptyList<String>(), poster.takeSounds())
    }

    @Test
    fun silentWarningSourceKeepsTheNotificationAndAnEmptyOneRemovesIt() = runTest {
        setUp(BackgroundSettings(areOfficialWarningsOn = true))
        alertsApi.reply = { redWarning(onset = "2026-12-28T07:00:00+00:00", expires = "2026-12-28T19:00:00+00:00") }
        alerts.refreshIfStale()
        center().announceEvents()
        assertEquals(1, poster.visible.size)

        clock.now = at("2026-12-28T13:00")
        alertsApi.reply = { throw IOException("offline") }
        alerts.refreshIfStale()
        center().announceEvents()
        assertEquals(1, poster.visible.size)

        alertsApi.reply = { MeteoalarmFeedDto(emptyList()) }
        alerts.refreshIfStale()
        center().announceEvents()
        assertTrue(poster.visible.isEmpty())
    }

    @Test
    fun officialWarningsOfAnotherCountyAreIgnored() = runTest {
        setUp(BackgroundSettings(areOfficialWarningsOn = true), countyCode = "RO113")
        alertsApi.reply = { redWarning(onset = "2026-12-28T07:00:00+00:00", expires = "2026-12-28T19:00:00+00:00") }
        alerts.refreshIfStale()
        center().announceEvents()

        assertTrue(poster.visible.isEmpty())
    }

    @Test
    fun morningSummaryIsShownOncePerDay() = runTest {
        setUp(BackgroundSettings(isMorningSummaryOn = true))
        clock.now = at("2026-12-28T06:59")
        storeForecast(rainFrom = null)
        assertTrue(center().deliverMorningSummaryIfDue())
        assertEquals(emptyList<String>(), poster.takeSounds())

        clock.now = at("2026-12-28T07:04")
        assertTrue(center().deliverMorningSummaryIfDue())
        assertTrue(center().deliverMorningSummaryIfDue())
        assertEquals(listOf("MORNING"), poster.takeSounds())

        clock.now = at("2026-12-29T07:04")
        storeForecast(rainFrom = null)
        assertTrue(center().deliverMorningSummaryIfDue())
        assertEquals(listOf("MORNING"), poster.takeSounds())
    }

    @Test
    fun morningSummaryWaitsForAForecastAndMarksAnOldOne() = runTest {
        setUp(BackgroundSettings(isMorningSummaryOn = true))
        clock.now = at("2026-12-28T07:04")
        storeForecast(rainFrom = null, fetchedAt = at("2026-12-27T18:00"))
        assertFalse(center().deliverMorningSummaryIfDue())
        assertEquals(emptyList<String>(), poster.takeSounds())

        storeForecast(rainFrom = null, fetchedAt = at("2026-12-27T22:00"))
        assertTrue(center().deliverMorningSummaryIfDue())
        assertEquals(listOf("MORNING outdated"), poster.takeSounds())
    }

    @Test
    fun choosingAnEarlierTimeWaitsForTomorrowAndALaterOneRingsToday() = runTest {
        setUp(BackgroundSettings())
        assertNull(center().nextMorningTrigger(Duration.ZERO))

        center().onMorningTimeChosen(7 * 60)
        choose { it.copy(isMorningSummaryOn = true, morningMinuteOfDay = 7 * 60) }
        assertEquals(local("2026-12-29T07:00"), center().nextMorningTrigger(Duration.ZERO))

        center().onMorningTimeChosen(13 * 60)
        choose { it.copy(morningMinuteOfDay = 13 * 60) }
        assertEquals(local("2026-12-28T13:00"), center().nextMorningTrigger(Duration.ZERO))
    }

    @Test
    fun aSummaryThatFailedIsRetriedAfterTheDelayAndNotAtOnce() = runTest {
        setUp(BackgroundSettings(isMorningSummaryOn = true))
        clock.now = at("2026-12-28T07:04")

        assertEquals(local("2026-12-28T07:19"), center().nextMorningTrigger(Duration.ofMinutes(15)))
    }

    @Test
    fun anUpdateJustBeforeTheChosenTimeDoesNotPostponeTheSummary() = runTest {
        setUp(BackgroundSettings(isMorningSummaryOn = true))
        clock.now = at("2026-12-28T06:55")

        assertEquals(local("2026-12-28T07:00"), center().nextMorningTrigger(Duration.ofMinutes(15)))
    }

    @Test
    fun withoutAnyCityNothingIsShownAndTheAlarmStopsForToday() = runTest {
        settings.updateBackground { BackgroundSettings(isMorningSummaryOn = true, isRainAlertOn = true) }
        clock.now = at("2026-12-28T07:04")

        center().announceEvents()
        assertTrue(center().deliverMorningSummaryIfDue())

        assertEquals(emptyList<String>(), poster.takeSounds())
        assertEquals(local("2026-12-29T07:00"), center().nextMorningTrigger(Duration.ZERO))
    }

    /** A new instance every time, as after the process was stopped. Only the stores survive. */
    private fun center() = NotificationCenter(
        settingsRepository = settings,
        placeRepository = PlaceRepository(places, counties),
        weatherRepository = WeatherRepository(
            forecastApi = unused<OpenMeteoForecastApi>(),
            airQualityApi = unused<OpenMeteoAirQualityApi>(),
            geocodingApi = unused<OpenMeteoGeocodingApi>(),
            forecastDao = forecasts,
            codec = codec,
            clock = clock,
        ),
        alertRepository = alerts,
        countyLocator = counties,
        log = NotificationLogStore(logStorage, meteoalarmTestJson),
        poster = poster,
        contentFactory = PlainContentFactory(zone),
        clock = clock,
        phoneZone = { zone },
    )

    private suspend fun setUp(background: BackgroundSettings, countyCode: String = "RO321") {
        places.upsert(PlaceEntity(1L, "Bucharest", 44.43, 26.10, "RO", countyCode))
        choose { background }
    }

    private suspend fun choose(change: (BackgroundSettings) -> BackgroundSettings) = settings.updateBackground(change)

    private suspend fun storeForecast(rainFrom: Instant?, hours: Int = 0, fetchedAt: Instant = clock.now) {
        val rain = rainFrom?.let { it.epochSecond until it.epochSecond + hours * 3_600L }
        val start = clock.now.epochSecond / 3_600L * 3_600L - 12L * 3_600L
        val hourly = List(48) { index ->
            val time = start + index * 3_600L
            val isRaining = rain != null && time in rain
            hour(time, precipitationMm = if (isRaining) 1.0 else 0.0, probability = if (isRaining) 80 else 5)
        }
        forecasts.upsert(
            codec.toEntity(
                WeatherForecast(
                    placeId = 1L,
                    model = WeatherModel.AUTO,
                    fetchedAtEpochMillis = fetchedAt.toEpochMilli(),
                    timezone = zone.id,
                    utcOffsetSeconds = 7_200,
                    current = null,
                    hourly = hourly,
                    daily = emptyList(),
                ),
            ),
        )
    }

    /** The real red heat warning of July 2025, which includes Bucharest, moved to another day. */
    private fun redWarning(onset: String, expires: String): MeteoalarmFeedDto {
        val red = romaniaArchive("meteoalarm_romania_archive_20250725.xml").warnings
            .single { it.alert.info.single().severity == "Extreme" }
        val moved = red.alert.copy(info = red.alert.info.map { it.copy(onset = onset, expires = expires) })
        return MeteoalarmFeedDto(listOf(red.copy(alert = moved)))
    }

    private fun at(local: String): Instant = local(local).toInstant()

    private fun local(text: String): ZonedDateTime = LocalDateTime.parse(text).atZone(zone)

    private fun hour(epochSeconds: Long, precipitationMm: Double, probability: Int) = HourlyWeather(
        epochSeconds = epochSeconds,
        temperatureC = 5.0,
        relativeHumidityPercent = null,
        dewPointC = null,
        apparentTemperatureC = null,
        precipitationProbabilityPercent = probability,
        precipitationMm = precipitationMm,
        weatherCode = if (precipitationMm > 0.0) 61 else 3,
        pressureMslHpa = null,
        visibilityMeters = null,
        windSpeedKmh = null,
        windDirectionDegrees = null,
        windGustsKmh = null,
        uvIndex = null,
        isDay = true,
    )

    /** Deciding what to notify about must never touch the network. */
    private inline fun <reified T : Any> unused(): T = Proxy.newProxyInstance(
        T::class.java.classLoader,
        arrayOf(T::class.java),
    ) { _, method, _ -> error("Unexpected network call: ${method.name}") } as T

    private class MovableClock(var now: Instant) : Clock() {
        override fun getZone(): ZoneId = ZoneId.of("UTC")
        override fun withZone(zone: ZoneId): Clock = this
        override fun instant(): Instant = now
    }

    private class RecordingPoster : NotificationPoster {
        val visible = mutableMapOf<String, NotificationContent>()
        val blocked = mutableSetOf<CirrusChannel>()
        private val sounds = mutableListOf<String>()

        fun takeSounds(): List<String> = sounds.toList().also { sounds.clear() }

        override fun canPost(channel: CirrusChannel): Boolean = channel !in blocked

        override fun post(tag: String, content: NotificationContent) {
            visible[tag] = content
            sounds += content.title
        }

        override fun correctIfVisible(tag: String, content: NotificationContent) {
            if (tag in visible) visible[tag] = content
        }

        override fun cancel(tag: String) {
            visible -= tag
        }
    }

    private class PlainContentFactory(private val zone: ZoneId) : NotificationContentFactory {
        override fun threshold(event: ThresholdEvent, scope: NotificationScope) = content(
            CirrusChannel.THRESHOLDS,
            "${event.kind} ${Instant.ofEpochSecond(event.startEpochSeconds).atZone(zone).toLocalTime()}",
        )

        override fun official(alert: PlaceAlert, scope: NotificationScope) =
            content(CirrusChannel.OFFICIAL, "OFFICIAL ${alert.alert.level}")

        override fun morning(
            forecast: WeatherForecast,
            alerts: List<PlaceAlert>,
            isOutdated: Boolean,
            scope: NotificationScope,
        ) = content(CirrusChannel.MORNING, if (isOutdated) "MORNING outdated" else "MORNING")

        private fun content(channel: CirrusChannel, title: String) = NotificationContent(
            channel = channel,
            title = title,
            text = "",
            expandedText = "",
            target = LaunchTarget(1L),
            expiresAtEpochSeconds = Long.MAX_VALUE,
        )
    }
}
