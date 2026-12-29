package io.github.chiciota.cirrus.data.remote.radar

import io.github.chiciota.cirrus.domain.RadarSource
import io.github.chiciota.cirrus.domain.RequestBudget
import io.github.chiciota.cirrus.domain.model.RadarFrame
import io.github.chiciota.cirrus.domain.model.RadarTile
import java.io.IOException
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * RainViewer keeps the last two hours, up to zoom 7, and allows 100 requests a minute from one
 * address. The singleton holds the count and the tiles, so leaving the screen and coming back
 * neither resets the limit nor downloads the same images again.
 */
@Singleton
class RainViewerRadarSource @Inject constructor(
    private val api: RainViewerApi,
    clock: Clock,
) : RadarSource {

    private val budget = RequestBudget(
        clock = clock,
        limit = REQUESTS_PER_MINUTE,
        backgroundLimit = BACKGROUND_REQUESTS_PER_MINUTE,
    )
    private val cache = TileCache(CACHE_BYTES)

    override val maxZoom: Int = MAX_ZOOM

    override suspend fun frames(): List<RadarFrame> {
        budget.acquire(urgent = true)
        val maps = api.getMaps()
        if (!maps.host.startsWith("https://")) throw IOException("Radar host is not secure")
        return maps.radar.past
            .map { RadarFrame(timeEpochSeconds = it.time, location = maps.host + it.path) }
            .distinctBy { it.timeEpochSeconds }
            .sortedBy { it.timeEpochSeconds }
    }

    override suspend fun tile(frame: RadarFrame, tile: RadarTile, urgent: Boolean): ByteArray {
        require(tile.zoom in 0..MAX_ZOOM) { "RainViewer has no images at zoom ${tile.zoom}" }
        val url = tileUrl(frame, tile)
        cache[url]?.let { return it }
        budget.acquire(urgent)
        // Retrofit has already read the whole body on its own thread.
        val png = api.getTile(url).use { it.bytes() }
        cache[url] = png
        return png
    }

    private fun tileUrl(frame: RadarFrame, tile: RadarTile): String =
        "${frame.location}/$TILE_SIZE/${tile.zoom}/${tile.x}/${tile.y}/$COLOR_SCHEME/$OPTIONS.png"

    companion object {
        const val MAX_ZOOM = 7

        /** Below the 100 that RainViewer allows, in case its clock and ours do not agree. */
        const val REQUESTS_PER_MINUTE = 90
        const val BACKGROUND_REQUESTS_PER_MINUTE = 78

        private const val TILE_SIZE = 512

        /** "Universal Blue", the only scheme still offered. */
        private const val COLOR_SCHEME = 2

        /** Smoothed, with snow in its own colors. */
        private const val OPTIONS = "1_1"
        private const val CACHE_BYTES = 12 * 1024 * 1024
    }
}

/** The most recently used tiles, up to [maxBytes]. */
private class TileCache(private val maxBytes: Int) {
    private val entries = LinkedHashMap<String, ByteArray>(64, 0.75f, true)
    private var size = 0

    @Synchronized
    operator fun get(url: String): ByteArray? = entries[url]

    @Synchronized
    operator fun set(url: String, png: ByteArray) {
        size += png.size - (entries.put(url, png)?.size ?: 0)
        val oldest = entries.entries.iterator()
        while (size > maxBytes && oldest.hasNext()) {
            size -= oldest.next().value.size
            oldest.remove()
        }
    }
}
