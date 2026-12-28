package io.github.chiciota.cirrus.data.repository

import io.github.chiciota.cirrus.data.local.AlertPayloadCodec
import io.github.chiciota.cirrus.data.remote.meteoalarm.FakeMeteoalarmApi
import io.github.chiciota.cirrus.data.remote.meteoalarm.InMemoryAlertFeedDao
import io.github.chiciota.cirrus.data.remote.meteoalarm.MeteoalarmApi
import io.github.chiciota.cirrus.data.remote.meteoalarm.MeteoalarmFeedDto
import io.github.chiciota.cirrus.data.remote.meteoalarm.MeteoalarmMapper
import io.github.chiciota.cirrus.data.remote.meteoalarm.meteoalarmFixture
import io.github.chiciota.cirrus.data.remote.meteoalarm.meteoalarmTestJson
import io.github.chiciota.cirrus.data.remote.meteoalarm.romaniaArchive
import io.github.chiciota.cirrus.domain.CountyLocator
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class AlertRepositoryTest {

    private val counties = CountyLocator.default()
    private val clock = MovableClock(Instant.parse("2025-07-25T17:05:18Z"))
    private val dao = InMemoryAlertFeedDao()
    private val warnings = mutableListOf<String>()
    private val july = romaniaArchive("meteoalarm_romania_archive_20250725.xml")

    @Test
    fun storesTheFeedAndReadsBackExactlyTheSameWarnings() = runTest {
        val repository = repository(FakeMeteoalarmApi { july })
        assertNull(repository.observeFeed().first())

        repository.refreshIfStale()

        val feed = requireNotNull(repository.observeFeed().first())
        assertEquals(MeteoalarmMapper.map(july, counties.countyNames.keys).alerts, feed.alerts)
        assertEquals(clock.millis(), feed.fetchedAtEpochMillis)
        assertFalse(feed.isUnavailable)
    }

    @Test
    fun aFailedFirstDownloadIsUnavailableAndNotAnEmptyList() = runTest {
        val repository = repository(FakeMeteoalarmApi { throw IOException("offline") })

        repository.refreshIfStale()

        val feed = requireNotNull(repository.observeFeed().first())
        assertTrue(feed.isUnavailable)
        assertNull(feed.fetchedAtEpochMillis)
    }

    @Test
    fun aLaterFailureKeepsTheKnownWarningsAndRecovers() = runTest {
        val api = FakeMeteoalarmApi { july }
        val repository = repository(api)
        repository.refreshIfStale()
        val downloadedAt = clock.millis()

        clock.advance(Duration.ofMinutes(20))
        api.reply = { throw IOException("offline") }
        repository.refreshIfStale()

        val offline = requireNotNull(repository.observeFeed().first())
        assertTrue(offline.isUnavailable)
        assertTrue(offline.alerts.isNotEmpty())
        assertEquals(downloadedAt, offline.fetchedAtEpochMillis)

        api.reply = { MeteoalarmFeedDto(emptyList()) }
        repository.refreshIfStale()

        val recovered = requireNotNull(repository.observeFeed().first())
        assertFalse(recovered.isUnavailable)
        assertTrue(recovered.alerts.isEmpty())
    }

    @Test
    fun aFreshFeedIsNotDownloadedAgainUnlessForced() = runTest {
        val api = FakeMeteoalarmApi { july }
        val repository = repository(api)

        repository.refreshIfStale()
        clock.advance(Duration.ofMinutes(14))
        repository.refreshIfStale()
        assertEquals(1, api.calls)

        repository.refreshIfStale(force = true)
        assertEquals(2, api.calls)
    }

    @Test
    fun unknownAreaCodesAreLogged() = runTest {
        repository(FakeMeteoalarmApi { meteoalarmFixture("meteoalarm_bulgaria.json") }).refreshIfStale()

        assertTrue(warnings.single().contains("BG424"))
        assertFalse(requireNotNull(dao.get("RO")).lastAttemptFailed)
    }

    @Test
    fun requestsTheRomanianFeedAndTreatsAnUnexpectedReplyAsUnavailable() = runTest {
        val urls = mutableListOf<String>()
        var body = """{"warnings":[]}"""
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            urls += chain.request().url.toString()
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(body.toResponseBody("application/json".toMediaType())).build()
        }.build()
        val api = Retrofit.Builder().baseUrl(MeteoalarmApi.BASE_URL).client(client)
            .addConverterFactory(meteoalarmTestJson.asConverterFactory("application/json".toMediaType()))
            .build().create(MeteoalarmApi::class.java)
        val repository = repository(api)

        repository.refreshIfStale()
        assertFalse(requireNotNull(repository.observeFeed().first()).isUnavailable)
        assertEquals("https://feeds.meteoalarm.org/api/v1/warnings/feeds-romania", urls.single())

        for (unexpected in listOf("{}", "<html>maintenance</html>", "")) {
            body = unexpected
            repository.refreshIfStale(force = true)
            assertTrue(unexpected, requireNotNull(repository.observeFeed().first()).isUnavailable)
        }
    }

    private fun repository(api: MeteoalarmApi) = AlertRepository(
        api = api,
        dao = dao,
        codec = AlertPayloadCodec(meteoalarmTestJson),
        countyLocator = counties,
        clock = clock,
        diagnostics = { warnings += it },
    )

    private class MovableClock(private var now: Instant) : Clock() {
        fun advance(by: Duration) {
            now = now.plus(by)
        }

        override fun instant(): Instant = now
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = this
    }
}
