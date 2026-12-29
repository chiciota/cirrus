package io.github.chiciota.cirrus.domain.model

/** One radar image of the whole coverage, taken at [timeEpochSeconds]. */
data class RadarFrame(
    val timeEpochSeconds: Long,
    /** Where the source keeps this frame. Only the source that made it knows how to read it. */
    val location: String,
)

/** One square of the standard web map, 512 px wide. */
data class RadarTile(val zoom: Int, val x: Int, val y: Int)

/**
 * The block of tiles that covers what the map shows. [minX] is not wrapped at the 180th meridian,
 * so the bounds stay continuous there; [tiles] already carries the wrapped numbers.
 */
data class RadarTileGrid(
    val zoom: Int,
    val minX: Int,
    val minY: Int,
    val columns: Int,
    val rows: Int,
) {
    /** Row by row, from the north-west corner. */
    val tiles: List<RadarTile> by lazy {
        val worldSize = 1 shl zoom
        (0 until rows).flatMap { row ->
            (0 until columns).map { column ->
                RadarTile(zoom, Math.floorMod(minX + column, worldSize), minY + row)
            }
        }
    }

    fun contains(other: RadarTileGrid): Boolean =
        zoom == other.zoom &&
            other.minX >= minX && other.minX + other.columns <= minX + columns &&
            other.minY >= minY && other.minY + other.rows <= minY + rows
}

data class GeoBounds(
    val north: Double,
    val south: Double,
    val west: Double,
    val east: Double,
)
