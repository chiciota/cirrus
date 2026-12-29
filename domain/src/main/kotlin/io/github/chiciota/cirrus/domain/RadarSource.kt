package io.github.chiciota.cirrus.domain

import io.github.chiciota.cirrus.domain.model.RadarFrame
import io.github.chiciota.cirrus.domain.model.RadarTile

/**
 * Where radar images come from. The free service behind it has already been cut back once, so the
 * rest of the app only knows this interface and another source can take its place.
 */
interface RadarSource {
    /** The most detailed zoom level that has images. */
    val maxZoom: Int

    /** Available frames, oldest first. They only cover the past. */
    suspend fun frames(): List<RadarFrame>

    /**
     * The PNG of one tile. It may wait to stay under the request limit of the source; an [urgent]
     * tile, one the user is looking at, may use requests that background loading must leave free.
     */
    suspend fun tile(frame: RadarFrame, tile: RadarTile, urgent: Boolean): ByteArray
}
