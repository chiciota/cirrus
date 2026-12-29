package io.github.chiciota.cirrus.ui.radar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.chiciota.cirrus.domain.RadarPlayback
import io.github.chiciota.cirrus.domain.RadarSource
import io.github.chiciota.cirrus.domain.RadarTiles
import io.github.chiciota.cirrus.domain.model.GeoBounds
import io.github.chiciota.cirrus.domain.model.RadarFrame
import io.github.chiciota.cirrus.domain.model.RadarTile
import io.github.chiciota.cirrus.domain.model.RadarTileGrid
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** The PNG tiles of one frame, for the area of [grid]. */
class RadarImage(
    val frame: RadarFrame,
    val grid: RadarTileGrid,
    val tiles: Map<RadarTile, ByteArray>,
)

data class RadarUiState(
    val frames: List<RadarFrame> = emptyList(),
    val images: Map<RadarFrame, RadarImage> = emptyMap(),
    val selectedIndex: Int = 0,
    val isPlaying: Boolean = false,
    /** The radar could not be read. Frames that are already loaded stay usable. */
    val hasProblem: Boolean = false,
) {
    val selectedFrame: RadarFrame? get() = frames.getOrNull(selectedIndex)

    /** Stays on the previous image until the picked frame has arrived. */
    val image: RadarImage? get() = selectedFrame?.let(images::get)
    val canPlay: Boolean get() = images.size > 1

    fun isLoaded(index: Int): Boolean = frames.getOrNull(index) in images
}

/**
 * Loads the newest radar frame first and the older ones one at a time, for the visible area only.
 * It asks for nothing until the screen is open.
 */
@HiltViewModel
class RadarViewModel @Inject constructor(
    private val source: RadarSource,
    mapEngine: MapEngine,
) : ViewModel() {

    val isMapSupported: Boolean = mapEngine.start()

    private val state = MutableStateFlow(RadarUiState())
    val uiState: StateFlow<RadarUiState> = state.asStateFlow()

    private val grid = MutableStateFlow<RadarTileGrid?>(null)

    /** Raised to load again after a failure. */
    private val attempt = MutableStateFlow(0)
    private var refreshJob: Job? = null
    private var playJob: Job? = null

    init {
        viewModelScope.launch {
            combine(
                state.map { it.frames }.distinctUntilChanged(),
                grid,
                state.map { it.missingSelection() }.distinctUntilChanged(),
                attempt,
            ) { frames, area, _, _ -> frames to area }
                .collectLatest { (frames, area) -> if (area != null) loadFrames(frames, area) }
        }
    }

    fun onScreenStarted() {
        if (!isMapSupported || refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            while (isActive) {
                refreshFrames()
                delay(REFRESH_MILLIS)
            }
        }
    }

    fun onScreenStopped() {
        refreshJob?.cancel()
        pause()
    }

    fun onAreaVisible(visible: GeoBounds, mapZoom: Double) {
        val needed = RadarTiles.gridFor(visible, mapZoom, source.maxZoom)
        grid.update { current -> if (current?.contains(needed) == true) current else needed }
    }

    fun select(index: Int) {
        pause()
        state.update { it.copy(selectedIndex = index.coerceIn(0, (it.frames.size - 1).coerceAtLeast(0))) }
    }

    fun togglePlayback() {
        if (state.value.isPlaying) pause() else play()
    }

    fun retry() {
        state.update { it.copy(hasProblem = false) }
        attempt.update { it + 1 }
        refreshJob?.cancel()
        refreshJob = null
        onScreenStarted()
    }

    private fun play() {
        if (!state.value.canPlay) return
        state.update { it.copy(isPlaying = true) }
        playJob = viewModelScope.launch {
            // From the newest frame there is nothing ahead, so the first step starts at once.
            var isFirstStep = true
            while (isActive) {
                val now = state.value
                val isAtTheEnd = now.selectedIndex == now.frames.lastIndex
                if (!(isFirstStep && isAtTheEnd)) {
                    delay(RadarPlayback.holdMillis(now.selectedIndex, now.frames.size))
                }
                isFirstStep = false
                state.update {
                    it.copy(
                        selectedIndex = RadarPlayback.nextToPlay(
                            frameCount = it.frames.size,
                            selected = it.selectedIndex,
                            isLoaded = it::isLoaded,
                        ),
                    )
                }
            }
        }
    }

    private fun pause() {
        playJob?.cancel()
        playJob = null
        state.update { it.copy(isPlaying = false) }
    }

    private suspend fun refreshFrames() {
        val frames = attemptOrNull { source.frames() }
        if (frames.isNullOrEmpty()) {
            state.update { it.copy(hasProblem = true) }
            return
        }
        // The service answers again, so images that failed before are worth another try.
        if (state.value.hasProblem) attempt.update { it + 1 }
        state.update { it.withFrames(frames) }
    }

    private suspend fun loadFrames(frames: List<RadarFrame>, area: RadarTileGrid) {
        val failed = mutableSetOf<Int>()
        var failuresInARow = 0
        while (failuresInARow < MAX_FAILURES_IN_A_ROW) {
            val now = state.value
            val index = RadarPlayback.nextToLoad(frames.size, now.selectedIndex) { candidate ->
                candidate in failed || now.images[frames[candidate]]?.grid == area
            } ?: return
            val frame = frames[index]
            val image = attemptOrNull { loadImage(frame, area, urgent = index == now.selectedIndex) }
            if (image == null) {
                failed += index
                failuresInARow++
                state.update { it.copy(hasProblem = true) }
            } else {
                failuresInARow = 0
                state.update { it.copy(images = it.images + (frame to image), hasProblem = false) }
            }
        }
    }

    private suspend fun loadImage(
        frame: RadarFrame,
        area: RadarTileGrid,
        urgent: Boolean,
    ): RadarImage = coroutineScope {
        val tiles = area.tiles.distinct()
            .map { tile -> async { tile to source.tile(frame, tile, urgent) } }
            .awaitAll()
            .toMap()
        RadarImage(frame, area, tiles)
    }

    /** Any failure of the radar ends here, as a missing image and a note on this screen. */
    private suspend fun <T> attemptOrNull(block: suspend () -> T): T? = try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }

    private fun RadarUiState.missingSelection(): RadarFrame? =
        selectedFrame.takeIf { it !in images }

    private fun RadarUiState.withFrames(newFrames: List<RadarFrame>): RadarUiState {
        val wasOnNewest = frames.isEmpty() || selectedIndex == frames.lastIndex
        val sameFrame = newFrames.indexOf(selectedFrame)
        return copy(
            frames = newFrames,
            images = images.filterKeys { it in newFrames },
            selectedIndex = if (wasOnNewest || sameFrame < 0) newFrames.lastIndex else sameFrame,
            hasProblem = false,
        )
    }

    private companion object {
        /** RainViewer adds a frame every ten minutes. */
        const val REFRESH_MILLIS = 5 * 60 * 1000L
        const val MAX_FAILURES_IN_A_ROW = 2
    }
}
