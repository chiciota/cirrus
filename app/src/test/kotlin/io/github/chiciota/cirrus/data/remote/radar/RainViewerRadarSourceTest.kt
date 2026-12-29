package io.github.chiciota.cirrus.data.remote.radar

import io.github.chiciota.cirrus.domain.model.RadarFrame
import io.github.chiciota.cirrus.domain.model.RadarTile
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class RainViewerRadarSourceTest {

    private val json = Json { ignoreUnknownKeys = true }
    private val captured = requireNotNull(
        javaClass.classLoader?.getResource("fixtures/rainviewer_maps.json"),
    ).readText()
    private val clock = Clock.fixed(Instant.ofEpochSecond(1_798_558_300L), ZoneOffset.UTC)

    @Test
    fun aCapturedReplyGivesTheLastTwoHoursInOrder() = runTest {
        val frames = RainViewerRadarSource(FakeApi(captured), clock).frames()

        assertEquals(13, frames.size)
        assertEquals(
            RadarFrame(1_798_551_000L, "https://tilecache.rainviewer.com/v2/radar/c863efe8f9bd"),
            frames.first(),
        )
        assertTrue(frames.zipWithNext().all { (a, b) -> b.timeEpochSeconds - a.timeEpochSeconds == 600L })
    }

    @Test
    fun tilesUseTheAddressFormatThatTheServerAnswersTo() = runTest {
        val api = FakeApi(captured)
        val source = RainViewerRadarSource(api, clock)

        source.tile(source.frames().last(), RadarTile(zoom = 6, x = 36, y = 22), urgent = true)

        assertTrue(api.tileUrls.single().endsWith("/512/6/36/22/2/1_1.png"))
    }

    @Test
    fun aTileIsDownloadedOnlyOnce() = runTest {
        val api = FakeApi(captured)
        val source = RainViewerRadarSource(api, clock)
        val frame = source.frames().last()
        val tile = RadarTile(zoom = 6, x = 36, y = 22)

        val first = source.tile(frame, tile, urgent = true)
        val second = source.tile(frame, tile, urgent = false)

        assertArrayEquals(first, second)
        assertEquals(1, api.tileUrls.size)
    }

    @Test
    fun aZoomWithoutImagesIsNeverRequested() = runTest {
        val api = FakeApi(captured)
        val source = RainViewerRadarSource(api, clock)
        val frame = source.frames().last()

        assertFailure<IllegalArgumentException> {
            source.tile(frame, RadarTile(zoom = 8, x = 144, y = 88), urgent = true)
        }
        assertTrue(api.tileUrls.isEmpty())
    }

    @Test
    fun aReplyWithoutRadarIsAnErrorAndNotAnEmptyRadar() = runTest {
        assertFailure<SerializationException> {
            RainViewerRadarSource(FakeApi("""{"version":"2.0","host":"https://example.com"}"""), clock).frames()
        }
    }

    @Test
    fun aHostWithoutEncryptionIsRefused() = runTest {
        val changed = captured.replace("https://tilecache", "http://tilecache")

        assertFailure<IOException> { RainViewerRadarSource(FakeApi(changed), clock).frames() }
    }

    private suspend inline fun <reified T : Throwable> assertFailure(block: () -> Unit) {
        try {
            block()
        } catch (error: Throwable) {
            assertTrue("Unexpected $error", error is T)
            return
        }
        fail("Expected ${T::class.simpleName}")
    }

    private inner class FakeApi(private val reply: String) : RainViewerApi {
        val tileUrls = mutableListOf<String>()

        override suspend fun getMaps(): RainViewerMapsDto = json.decodeFromString(reply)

        override suspend fun getTile(url: String): ResponseBody {
            tileUrls += url
            return url.encodeToByteArray().toResponseBody()
        }
    }
}
