package io.github.chiciota.cirrus.domain

import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.InputStream
import java.util.zip.GZIPInputStream
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class CountyMatch(
    val nuts3Code: String,
    val name: String,
)

/**
 * Offline Romania coordinate -> county (NUTS3) lookup backed by simplified geoBoundaries ROU ADM1
 * polygons (CC BY 4.0) bundled as a compressed binary resource.
 *
 * - Exact point-in-polygon test handles multi-polygons and interior holes (e.g. Bucharest inside Ilfov).
 * - Coastal/border fallback: when [countryCode] is `"RO"` and the point lies outside all polygons
 *   by at most [MAX_FALLBACK_DISTANCE_KM] (5 km), returns the nearest county.
 * - When [countryCode] is null or not `"RO"`, no coastal/border guess is made.
 */
class CountyLocator private constructor(
    private val counties: List<CountyGeometry>,
) {

    fun findCounty(
        latitude: Double,
        longitude: Double,
        countryCode: String? = null,
    ): CountyMatch? {
        if (!latitude.isFinite() || !longitude.isFinite()) return null
        if (latitude !in ROMANIA_MIN_LAT..ROMANIA_MAX_LAT ||
            longitude !in ROMANIA_MIN_LON..ROMANIA_MAX_LON
        ) {
            return null
        }

        // Pass 1: Exact point-in-polygon (including hole checks so Bucharest never matches Ilfov).
        for (county in counties) {
            if (!county.bounds.contains(latitude, longitude, marginDeg = 0.0)) continue
            if (county.containsPoint(latitude, longitude)) {
                return CountyMatch(nuts3Code = county.nuts3Code, name = county.name)
            }
        }

        // Pass 2: 5 km coastal/border fallback ONLY when country is known to be Romania.
        if (!countryCode.equals(ROMANIA_ISO, ignoreCase = true)) {
            return null
        }

        var nearest: CountyGeometry? = null
        var nearestDistKm = Double.POSITIVE_INFINITY
        for (county in counties) {
            if (!county.bounds.contains(latitude, longitude, marginDeg = BBOX_FALLBACK_MARGIN_DEG)) {
                continue
            }
            val distKm = county.distanceToBoundaryKm(latitude, longitude)
            if (distKm < nearestDistKm) {
                nearestDistKm = distKm
                nearest = county
            }
        }

        return if (nearest != null && nearestDistKm <= MAX_FALLBACK_DISTANCE_KM) {
            CountyMatch(nuts3Code = nearest.nuts3Code, name = nearest.name)
        } else {
            null
        }
    }

    val countyCount: Int get() = counties.size

    /** NUTS3 code -> county name with Romanian diacritics, for all 42 counties. */
    val countyNames: Map<String, String> = counties.associate { it.nuts3Code to it.name }

    /**
     * County borders up to [reachKm] away from a point, for a small map that needs no download.
     * Every line is a run of x, y pairs: kilometres east and south of the point.
     */
    fun bordersAround(latitude: Double, longitude: Double, reachKm: Double): List<FloatArray> {
        val kmPerDegreeLon = KM_PER_DEGREE_LAT * cos(Math.toRadians(latitude))
        val lines = mutableListOf<FloatArray>()
        for (ring in counties.flatMap { it.polygons }.map { it.outer }) {
            val line = ArrayList<Float>()
            for (i in 0..ring.size) {
                val point = i % ring.size
                val x = ((ring.lons[point] - longitude) * kmPerDegreeLon).toFloat()
                val y = ((latitude - ring.lats[point]) * KM_PER_DEGREE_LAT).toFloat()
                val isNear = abs(x) <= reachKm && abs(y) <= reachKm
                val isApart = line.isEmpty() ||
                    hypot(x - line[line.size - 2], y - line.last()) >= MIN_BORDER_STEP_KM
                if (isNear && isApart) {
                    line += x
                    line += y
                } else if (!isNear && line.isNotEmpty()) {
                    lines += line.toFloatArray()
                    line.clear()
                }
            }
            if (line.isNotEmpty()) lines += line.toFloatArray()
        }
        return lines.filter { it.size >= 4 }
    }

    private data class BoundingBox(
        val minLat: Double,
        val maxLat: Double,
        val minLon: Double,
        val maxLon: Double,
    ) {
        fun contains(lat: Double, lon: Double, marginDeg: Double): Boolean =
            lat >= minLat - marginDeg &&
                lat <= maxLat + marginDeg &&
                lon >= minLon - marginDeg &&
                lon <= maxLon + marginDeg
    }

    private class Ring(
        val lons: FloatArray,
        val lats: FloatArray,
    ) {
        val size: Int get() = lons.size

        fun containsPoint(lat: Double, lon: Double): Boolean {
            var inside = false
            var j = size - 1
            for (i in 0 until size) {
                val xi = lons[i].toDouble()
                val yi = lats[i].toDouble()
                val xj = lons[j].toDouble()
                val yj = lats[j].toDouble()

                val intersects = ((yi > lat) != (yj > lat)) &&
                    (lon < (xj - xi) * (lat - yi) / (yj - yi) + xi)
                if (intersects) inside = !inside
                j = i
            }
            return inside
        }

        fun minDistanceKm(lat: Double, lon: Double): Double {
            val cosLat = cos(Math.toRadians(lat))
            var minDistSq = Double.POSITIVE_INFINITY
            var j = size - 1
            for (i in 0 until size) {
                val dSq = pointToSegmentDistKmSq(
                    px = lon,
                    py = lat,
                    ax = lons[j].toDouble(),
                    ay = lats[j].toDouble(),
                    bx = lons[i].toDouble(),
                    by = lats[i].toDouble(),
                    cosLat = cosLat,
                )
                if (dSq < minDistSq) minDistSq = dSq
                j = i
            }
            return sqrt(minDistSq)
        }
    }

    private class Polygon(
        val outer: Ring,
        val holes: List<Ring>,
        val bounds: BoundingBox,
    ) {
        fun containsPoint(lat: Double, lon: Double): Boolean {
            if (!bounds.contains(lat, lon, marginDeg = 0.0)) return false
            if (!outer.containsPoint(lat, lon)) return false
            return holes.none { it.containsPoint(lat, lon) }
        }
    }

    private class CountyGeometry(
        val nuts3Code: String,
        val name: String,
        val polygons: List<Polygon>,
        val bounds: BoundingBox,
    ) {
        fun containsPoint(lat: Double, lon: Double): Boolean =
            polygons.any { it.containsPoint(lat, lon) }

        fun distanceToBoundaryKm(lat: Double, lon: Double): Double {
            var best = Double.POSITIVE_INFINITY
            for (poly in polygons) {
                if (!poly.bounds.contains(lat, lon, marginDeg = BBOX_FALLBACK_MARGIN_DEG)) continue
                val d = poly.outer.minDistanceKm(lat, lon)
                if (d < best) best = d
            }
            return best
        }
    }

    companion object {
        private const val RESOURCE_PATH = "romania_counties.bin.gz"
        private const val ROMANIA_ISO = "RO"
        private const val ROMANIA_MIN_LAT = 43.2
        private const val ROMANIA_MAX_LAT = 48.6
        private const val ROMANIA_MIN_LON = 19.9
        private const val ROMANIA_MAX_LON = 30.2
        private const val MAX_FALLBACK_DISTANCE_KM = 5.0
        private const val BBOX_FALLBACK_MARGIN_DEG = 0.08
        private const val KM_PER_DEGREE_LAT = 111.32
        private const val MIN_BORDER_STEP_KM = 1f

        private val defaultInstance: CountyLocator by lazy {
            val stream = requireNotNull(
                CountyLocator::class.java.classLoader?.getResourceAsStream(RESOURCE_PATH),
            ) { "Missing bundled Romania counties resource: $RESOURCE_PATH" }
            stream.use { loadFromGzipStream(it) }
        }

        fun default(): CountyLocator = defaultInstance

        fun loadFromGzipStream(inputStream: InputStream): CountyLocator {
            DataInputStream(BufferedInputStream(GZIPInputStream(inputStream))).use { dis ->
                val countyCount = dis.readInt()
                val counties = ArrayList<CountyGeometry>(countyCount)
                repeat(countyCount) {
                    val code = dis.readUTF()
                    val name = dis.readUTF()
                    val polyCount = dis.readInt()
                    val polygons = ArrayList<Polygon>(polyCount)

                    var cMinLat = Double.POSITIVE_INFINITY
                    var cMaxLat = Double.NEGATIVE_INFINITY
                    var cMinLon = Double.POSITIVE_INFINITY
                    var cMaxLon = Double.NEGATIVE_INFINITY

                    repeat(polyCount) {
                        val ringCount = dis.readInt()
                        val rings = ArrayList<Ring>(ringCount)
                        var pMinLat = Double.POSITIVE_INFINITY
                        var pMaxLat = Double.NEGATIVE_INFINITY
                        var pMinLon = Double.POSITIVE_INFINITY
                        var pMaxLon = Double.NEGATIVE_INFINITY

                        repeat(ringCount) { ringIdx ->
                            val pointCount = dis.readInt()
                            val lons = FloatArray(pointCount)
                            val lats = FloatArray(pointCount)
                            for (i in 0 until pointCount) {
                                val lon = dis.readFloat()
                                val lat = dis.readFloat()
                                lons[i] = lon
                                lats[i] = lat
                                if (ringIdx == 0) {
                                    pMinLat = min(pMinLat, lat.toDouble())
                                    pMaxLat = max(pMaxLat, lat.toDouble())
                                    pMinLon = min(pMinLon, lon.toDouble())
                                    pMaxLon = max(pMaxLon, lon.toDouble())
                                }
                            }
                            rings.add(Ring(lons = lons, lats = lats))
                        }

                        if (rings.isNotEmpty()) {
                            cMinLat = min(cMinLat, pMinLat)
                            cMaxLat = max(cMaxLat, pMaxLat)
                            cMinLon = min(cMinLon, pMinLon)
                            cMaxLon = max(cMaxLon, pMaxLon)
                            polygons.add(
                                Polygon(
                                    outer = rings.first(),
                                    holes = if (rings.size > 1) rings.drop(1) else emptyList(),
                                    bounds = BoundingBox(pMinLat, pMaxLat, pMinLon, pMaxLon),
                                ),
                            )
                        }
                    }

                    counties.add(
                        CountyGeometry(
                            nuts3Code = code,
                            name = name,
                            polygons = polygons,
                            bounds = BoundingBox(cMinLat, cMaxLat, cMinLon, cMaxLon),
                        ),
                    )
                }
                return CountyLocator(counties)
            }
        }

        private fun pointToSegmentDistKmSq(
            px: Double,
            py: Double,
            ax: Double,
            ay: Double,
            bx: Double,
            by: Double,
            cosLat: Double,
        ): Double {
            val scaleX = KM_PER_DEGREE_LAT * cosLat
            val scaleY = KM_PER_DEGREE_LAT
            val x1 = (ax - px) * scaleX
            val y1 = (ay - py) * scaleY
            val x2 = (bx - px) * scaleX
            val y2 = (by - py) * scaleY
            val dx = x2 - x1
            val dy = y2 - y1
            val lenSq = dx * dx + dy * dy
            if (lenSq == 0.0) return x1 * x1 + y1 * y1
            val t = (-(x1 * dx + y1 * dy) / lenSq).coerceIn(0.0, 1.0)
            val cx = x1 + t * dx
            val cy = y1 + t * dy
            return cx * cx + cy * cy
        }

        internal fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val meanLatRad = Math.toRadians((lat1 + lat2) / 2.0)
            val dx = (lon2 - lon1) * KM_PER_DEGREE_LAT * cos(meanLatRad)
            val dy = (lat2 - lat1) * KM_PER_DEGREE_LAT
            return hypot(dx, dy)
        }
    }
}
