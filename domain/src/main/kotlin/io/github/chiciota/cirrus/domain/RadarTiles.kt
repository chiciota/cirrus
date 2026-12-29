package io.github.chiciota.cirrus.domain

import io.github.chiciota.cirrus.domain.model.GeoBounds
import io.github.chiciota.cirrus.domain.model.RadarTileGrid
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.sinh
import kotlin.math.tan

/** Web Mercator arithmetic between map coordinates and radar tiles. */
object RadarTiles {
    /** Enough for a phone in any orientation. Larger screens get a coarser zoom instead. */
    const val MAX_TILES = 9

    private const val MAX_LATITUDE = 85.0511

    /**
     * Tiles covering [visible] when the map is at [mapZoom]. The zoom is rounded down and never
     * passes [maxZoom]: beyond it the server answers with a "not supported" picture.
     */
    fun gridFor(visible: GeoBounds, mapZoom: Double, maxZoom: Int): RadarTileGrid {
        var zoom = floor(mapZoom).toInt().coerceIn(0, maxZoom)
        var grid = gridAt(visible, zoom)
        while (zoom > 0 && grid.columns * grid.rows > MAX_TILES) {
            zoom--
            grid = gridAt(visible, zoom)
        }
        return grid
    }

    fun boundsOf(grid: RadarTileGrid): GeoBounds = GeoBounds(
        north = latitudeOf(grid.minY, grid.zoom),
        south = latitudeOf(grid.minY + grid.rows, grid.zoom),
        west = longitudeOf(grid.minX, grid.zoom),
        east = longitudeOf(grid.minX + grid.columns, grid.zoom),
    )

    private fun gridAt(visible: GeoBounds, zoom: Int): RadarTileGrid {
        val worldSize = 1 shl zoom
        val minX = floor(column(visible.west, zoom)).toInt()
        val maxX = floor(column(visible.east, zoom)).toInt().coerceIn(minX, minX + worldSize - 1)
        val minY = floor(row(visible.north, zoom)).toInt().coerceIn(0, worldSize - 1)
        val maxY = floor(row(visible.south, zoom)).toInt().coerceIn(minY, worldSize - 1)
        return RadarTileGrid(zoom, minX, minY, maxX - minX + 1, maxY - minY + 1)
    }

    private fun column(longitude: Double, zoom: Int): Double =
        (longitude + 180.0) / 360.0 * (1 shl zoom)

    private fun row(latitude: Double, zoom: Int): Double {
        val radians = Math.toRadians(latitude.coerceIn(-MAX_LATITUDE, MAX_LATITUDE))
        return (1.0 - ln(tan(PI / 4.0 + radians / 2.0)) / PI) / 2.0 * (1 shl zoom)
    }

    private fun longitudeOf(column: Int, zoom: Int): Double =
        column.toDouble() / (1 shl zoom) * 360.0 - 180.0

    private fun latitudeOf(row: Int, zoom: Int): Double =
        Math.toDegrees(atan(sinh(PI * (1.0 - 2.0 * row / (1 shl zoom)))))
}
