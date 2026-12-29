package io.github.chiciota.cirrus.domain

import io.github.chiciota.cirrus.domain.model.GeoBounds
import io.github.chiciota.cirrus.domain.model.RadarTile
import io.github.chiciota.cirrus.domain.model.RadarTileGrid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RadarTilesTest {

    private val aroundBucharest = GeoBounds(north = 47.5, south = 41.0, west = 23.5, east = 28.7)

    @Test
    fun bucharestFallsInItsKnownTile() {
        val point = GeoBounds(north = 44.43, south = 44.43, west = 26.10, east = 26.10)

        assertEquals(
            listOf(RadarTile(zoom = 6, x = 36, y = 23)),
            RadarTiles.gridFor(point, mapZoom = 6.4, maxZoom = 7).tiles,
        )
    }

    @Test
    fun zoomNeverPassesTheLastSupportedLevel() {
        val close = GeoBounds(north = 44.6, south = 44.3, west = 26.0, east = 26.3)

        listOf(7.0, 7.9, 8.0, 9.5, 14.0).forEach { mapZoom ->
            assertEquals(7, RadarTiles.gridFor(close, mapZoom, maxZoom = 7).zoom)
        }
    }

    @Test
    fun theGridCoversEverythingThatIsVisible() {
        val bounds = RadarTiles.boundsOf(RadarTiles.gridFor(aroundBucharest, 6.2, maxZoom = 7))

        assertTrue(bounds.north >= aroundBucharest.north)
        assertTrue(bounds.south <= aroundBucharest.south)
        assertTrue(bounds.west <= aroundBucharest.west)
        assertTrue(bounds.east >= aroundBucharest.east)
    }

    @Test
    fun aLargeAreaUsesACoarserZoomInsteadOfMoreTiles() {
        val europe = GeoBounds(north = 65.0, south = 35.0, west = -10.0, east = 40.0)

        val grid = RadarTiles.gridFor(europe, mapZoom = 7.0, maxZoom = 7)

        assertTrue(grid.tiles.size <= RadarTiles.MAX_TILES)
        assertTrue(grid.zoom < 7)
    }

    @Test
    fun tilesWrapAroundThe180thMeridianWhileTheBoundsStayContinuous() {
        val fiji = GeoBounds(north = -15.0, south = -20.0, west = 176.0, east = 183.0)

        val grid = RadarTiles.gridFor(fiji, mapZoom = 5.0, maxZoom = 7)

        assertEquals(setOf(31, 0), grid.tiles.map { it.x }.toSet())
        val bounds = RadarTiles.boundsOf(grid)
        assertTrue(bounds.west <= 176.0 && bounds.east >= 183.0)
    }

    @Test
    fun thePolesDoNotProduceTilesOutsideTheMap() {
        val grid = RadarTiles.gridFor(GeoBounds(90.0, 80.0, 0.0, 20.0), mapZoom = 3.0, maxZoom = 7)

        assertTrue(grid.tiles.all { it.y in 0..7 })
    }

    @Test
    fun aGridContainsOnlySmallerGridsOfTheSameZoom() {
        val grid = RadarTileGrid(zoom = 6, minX = 35, minY = 21, columns = 3, rows = 3)

        assertTrue(grid.contains(grid.copy(minX = 36, columns = 2)))
        assertFalse(grid.contains(grid.copy(minX = 36)))
        assertFalse(grid.contains(grid.copy(zoom = 5, columns = 1, rows = 1)))
    }
}
