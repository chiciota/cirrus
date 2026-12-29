package io.github.chiciota.cirrus.ui.radar

import io.github.chiciota.cirrus.data.remote.radar.RainViewerApi
import io.github.chiciota.cirrus.data.remote.radar.RainViewerMapsDto
import io.github.chiciota.cirrus.data.remote.radar.RainViewerRadarSource
import io.github.chiciota.cirrus.domain.RadarSource
import io.github.chiciota.cirrus.domain.model.GeoBounds
import io.github.chiciota.cirrus.domain.model.RadarFrame
import io.github.chiciota.cirrus.domain.model.RadarTile
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RadarViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val aroundBucharest = GeoBounds(north = 47.0, south = 41.6, west = 23.9, east = 28.3)
    private val aroundCluj = GeoBounds(north = 49.2, south = 44.1, west = 14.0, east = 19.0)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun nothingIsRequestedBeforeTheScreenOpens() = runTest(dispatcher) {
        val source = FakeSource()
        RadarViewModel(source, supportedMap)

        advanceTimeBy(60_000L)

        assertEquals(0, source.frameRequests)
        assertTrue(source.tileRequests.isEmpty())
    }

    @Test
    fun theNewestFrameIsReadyFirstAndTheOthersFollow() = runTest(dispatcher) {
        val source = FakeSource()
        val viewModel = openRadar(source)

        assertEquals(source.all.lastIndex, viewModel.uiState.value.selectedIndex)
        assertEquals(source.all.last(), source.tileRequests.first().first)
        advanceTimeBy(5_000L)

        assertEquals(source.all.reversed(), source.tileRequests.map { it.first }.distinct())
        assertEquals(source.all.toSet(), viewModel.uiState.value.images.keys)
        viewModel.onScreenStopped()
    }

    @Test
    fun playbackLoopsThroughTheLoadedFramesAndStopsWithTheScreen() = runTest(dispatcher) {
        val viewModel = openRadar(FakeSource())
        advanceTimeBy(5_000L)

        viewModel.togglePlayback()
        runCurrent()
        val seen = mutableListOf(viewModel.uiState.value.selectedIndex)
        repeat(3) {
            advanceTimeBy(451L)
            seen += viewModel.uiState.value.selectedIndex
        }

        assertEquals(listOf(0, 1, 2, 3), seen)
        viewModel.onScreenStopped()
        assertFalse(viewModel.uiState.value.isPlaying)
    }

    @Test
    fun aRadarThatIsDownOnlyRaisesANoteAndRetryRecovers() = runTest(dispatcher) {
        val source = FakeSource(isDown = true)
        val viewModel = openRadar(source)

        assertTrue(viewModel.uiState.value.hasProblem)
        assertNull(viewModel.uiState.value.selectedFrame)

        source.isDown = false
        viewModel.retry()
        advanceTimeBy(1_000L)

        assertFalse(viewModel.uiState.value.hasProblem)
        assertNotNull(viewModel.uiState.value.image)
        viewModel.onScreenStopped()
    }

    @Test
    fun brokenImagesStopTheDownloadInsteadOfRepeatingIt() = runTest(dispatcher) {
        val source = FakeSource(brokenTiles = true)
        val viewModel = openRadar(source)
        advanceTimeBy(60_000L)

        assertTrue(viewModel.uiState.value.hasProblem)
        assertEquals(2, source.tileRequests.map { it.first }.distinct().size)
        viewModel.onScreenStopped()
    }

    @Test
    fun movingTheMapKeepsTheOldImageUntilTheNewOneArrives() = runTest(dispatcher) {
        val viewModel = openRadar(FakeSource())
        advanceTimeBy(5_000L)
        val before = viewModel.uiState.value.image

        viewModel.onAreaVisible(aroundCluj, mapZoom = 6.3)
        runCurrent()
        assertEquals(before, viewModel.uiState.value.image)
        advanceTimeBy(5_000L)

        assertTrue(viewModel.uiState.value.images.values.none { it.grid == before?.grid })
        viewModel.onScreenStopped()
    }

    @Test
    fun aPhoneWithoutMapSupportDownloadsNothing() = runTest(dispatcher) {
        val source = FakeSource()
        val viewModel = RadarViewModel(source, unsupportedMap)
        viewModel.onScreenStarted()
        viewModel.onAreaVisible(aroundBucharest, mapZoom = 6.3)

        advanceTimeBy(60_000L)

        assertEquals(0, source.frameRequests)
    }

    /** The real source and the real frame list, with a user who keeps dragging the map. */
    @Test
    fun aBusyUserNeverPassesTheRequestLimit() = runTest(dispatcher) {
        val api = CountingApi(this)
        val viewModel = RadarViewModel(RainViewerRadarSource(api, virtualClock()), supportedMap)
        viewModel.onScreenStarted()

        repeat(40) { step ->
            val shift = step * 6.0
            viewModel.onAreaVisible(GeoBounds(47.0, 41.6, 0.0 + shift, 4.4 + shift), mapZoom = 6.3)
            advanceTimeBy(4_000L)
            if (step % 5 == 0) viewModel.togglePlayback()
        }
        advanceTimeBy(180_000L)

        assertTrue(api.sentAt.size > 200)
        val busiest = api.sentAt.maxOf { start -> api.sentAt.count { it in start until start + 60_000L } }
        assertTrue("Sent $busiest requests in one minute", busiest <= 90)
        assertEquals(13, viewModel.uiState.value.images.size)
        viewModel.onScreenStopped()
    }

    private fun TestScope.openRadar(source: RadarSource): RadarViewModel {
        val viewModel = RadarViewModel(source, supportedMap)
        viewModel.onScreenStarted()
        viewModel.onAreaVisible(aroundBucharest, mapZoom = 6.3)
        advanceTimeBy(150L)
        return viewModel
    }

    private val supportedMap = object : MapEngine {
        override fun start() = true
    }
    private val unsupportedMap = object : MapEngine {
        override fun start() = false
    }

    private fun TestScope.virtualClock(): Clock = object : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId?): Clock = this
        override fun instant(): Instant = Instant.ofEpochMilli(currentTime)
    }

    private class FakeSource(
        var isDown: Boolean = false,
        private val brokenTiles: Boolean = false,
    ) : RadarSource {
        val all = List(5) { RadarFrame(timeEpochSeconds = 1_000_000L + it * 600L, location = "frame-$it") }
        val tileRequests = mutableListOf<Pair<RadarFrame, RadarTile>>()
        var frameRequests = 0

        override val maxZoom = 7

        override suspend fun frames(): List<RadarFrame> {
            frameRequests++
            if (isDown) throw IOException("down")
            return all
        }

        override suspend fun tile(frame: RadarFrame, tile: RadarTile, urgent: Boolean): ByteArray {
            tileRequests += frame to tile
            delay(100L)
            if (isDown || brokenTiles) throw IOException("broken")
            return byteArrayOf(1)
        }
    }

    private class CountingApi(private val scope: TestScope) : RainViewerApi {
        val sentAt = mutableListOf<Long>()
        private val maps: RainViewerMapsDto = Json { ignoreUnknownKeys = true }.decodeFromString(
            requireNotNull(javaClass.classLoader?.getResource("fixtures/rainviewer_maps.json")).readText(),
        )

        override suspend fun getMaps(): RainViewerMapsDto {
            sentAt += scope.currentTime
            return maps
        }

        override suspend fun getTile(url: String): ResponseBody {
            sentAt += scope.currentTime
            delay(80L)
            return byteArrayOf(1).toResponseBody()
        }
    }
}
