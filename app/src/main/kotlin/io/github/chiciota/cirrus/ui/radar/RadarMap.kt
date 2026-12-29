package io.github.chiciota.cirrus.ui.radar

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import io.github.chiciota.cirrus.domain.RadarTiles
import io.github.chiciota.cirrus.domain.model.GeoBounds
import io.github.chiciota.cirrus.ui.theme.AtmospherePalette
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.withContext
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngQuad
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.BackgroundLayer
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.RasterLayer
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.android.style.sources.ImageSource
import org.maplibre.geojson.Point

/** What the screen may ask of the map. */
@Stable
class RadarMapState {
    var isAwayFromPlace by mutableStateOf(false)
        internal set
    internal var host: RadarMapHost? = null

    fun recenter() {
        host?.recenter()
    }
}

@Composable
fun RadarMap(
    state: RadarMapState,
    latitude: Double,
    longitude: Double,
    image: RadarImage?,
    darkTheme: Boolean,
    isRomanian: Boolean,
    palette: AtmospherePalette,
    description: String,
    /** Raised to ask for the map again after a failure. */
    attempt: Int,
    onAreaVisible: (GeoBounds, mapZoom: Double) -> Unit,
    onMapLoaded: () -> Unit,
    onMapFailed: () -> Unit,
    onImageShown: (hasEchoes: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val place = LatLng(latitude, longitude)
    var camera by rememberSaveable(latitude, longitude) {
        mutableStateOf(doubleArrayOf(latitude, longitude, START_ZOOM))
    }
    val currentOnAreaVisible by rememberUpdatedState(onAreaVisible)
    val currentOnMapLoaded by rememberUpdatedState(onMapLoaded)
    val currentOnMapFailed by rememberUpdatedState(onMapFailed)

    val host = remember(place) {
        RadarMapHost(
            context = context,
            place = place,
            start = CameraPosition.Builder()
                .target(LatLng(camera[0], camera[1]))
                .zoom(camera[2])
                .build(),
            emptyColor = palette.middle.toArgb(),
            onCameraIdle = { position, visible ->
                val target = position.target ?: place
                camera = doubleArrayOf(target.latitude, target.longitude, position.zoom)
                state.isAwayFromPlace = abs(target.latitude - latitude) > AWAY_DEGREES ||
                    abs(target.longitude - longitude) > AWAY_DEGREES
                currentOnAreaVisible(visible, position.zoom)
            },
            onLoaded = { currentOnMapLoaded() },
            onFailed = { currentOnMapFailed() },
        )
    }
    val currentImage by rememberUpdatedState(image)
    val currentOnImageShown by rememberUpdatedState(onImageShown)

    // Effects are undone in reverse order: pause, stop, then destroy.
    DisposableEffect(host) {
        host.view.onCreate(null)
        state.host = host
        onDispose {
            state.host = null
            host.view.onDestroy()
        }
    }
    LifecycleStartEffect(host) {
        host.view.onStart()
        onStopOrDispose { host.view.onStop() }
    }
    LifecycleResumeEffect(host) {
        host.view.onResume()
        onPauseOrDispose { host.view.onPause() }
    }

    LaunchedEffect(host, darkTheme, isRomanian, attempt) {
        host.load(darkTheme, isRomanian, markerColor = palette.accent.toArgb())
    }
    LaunchedEffect(host) {
        val bitmap = RadarBitmap()
        // One at a time: every frame is drawn into the same bitmap.
        snapshotFlow { currentImage }.filterNotNull().collectLatest { newImage ->
            val drawn = withContext(Dispatchers.Default) { bitmap.draw(newImage) }
            host.show(drawn.bitmap, RadarTiles.boundsOf(newImage.grid))
            currentOnImageShown(drawn.hasEchoes)
        }
    }

    AndroidView(
        factory = { host.view },
        update = { it.contentDescription = description },
        modifier = modifier,
    )
}

/** Owns the map view and the three things Cirrus adds to it: radar, place marker, local names. */
internal class RadarMapHost(
    context: Context,
    private val place: LatLng,
    start: CameraPosition,
    emptyColor: Int,
    private val onCameraIdle: (CameraPosition, GeoBounds) -> Unit,
    private val onLoaded: () -> Unit,
    private val onFailed: () -> Unit,
) {
    val view = MapView(
        context,
        MapLibreMapOptions.createFromAttributes(context)
            .camera(start)
            .minZoomPreference(MIN_ZOOM)
            .maxZoomPreference(MAX_ZOOM)
            .rotateGesturesEnabled(false)
            .tiltGesturesEnabled(false)
            .compassEnabled(false)
            // Credits are written under the map, where they can also be read and tapped.
            .logoEnabled(false)
            .attributionEnabled(false)
            // A texture moves and fades together with the rest of the screen.
            .textureMode(true)
            .foregroundLoadColor(emptyColor),
    )

    private var map: MapLibreMap? = null
    private var style: Style? = null
    private var shown: Pair<Bitmap, GeoBounds>? = null

    init {
        view.addOnDidFailLoadingMapListener { onFailed() }
        view.addOnDidFinishLoadingMapListener { onLoaded() }
    }

    fun load(darkTheme: Boolean, isRomanian: Boolean, markerColor: Int) {
        view.getMapAsync { ready ->
            if (map == null) {
                map = ready
                ready.addOnCameraIdleListener { reportCamera(ready) }
            }
            style = null
            ready.setStyle(Style.Builder().fromUri(if (darkTheme) DARK_STYLE else LIGHT_STYLE)) { loaded ->
                style = loaded
                if (isRomanian) loaded.useRomanianNames()
                if (darkTheme) loaded.brightenForNight()
                loaded.addMarker(markerColor)
                shown?.let { (bitmap, bounds) -> loaded.showRadar(bitmap, bounds) }
                reportCamera(ready)
            }
        }
    }

    fun show(bitmap: Bitmap, bounds: GeoBounds) {
        shown = bitmap to bounds
        style?.showRadar(bitmap, bounds)
    }

    fun recenter() {
        map?.animateCamera(CameraUpdateFactory.newLatLngZoom(place, START_ZOOM), RECENTER_MS)
    }

    private fun reportCamera(ready: MapLibreMap) {
        val visible = ready.projection.visibleRegion.latLngBounds
        onCameraIdle(
            ready.cameraPosition,
            GeoBounds(
                north = visible.latitudeNorth,
                south = visible.latitudeSouth,
                west = visible.longitudeWest,
                east = visible.longitudeEast,
            ),
        )
    }

    private fun Style.showRadar(bitmap: Bitmap, bounds: GeoBounds) {
        val corners = LatLngQuad(
            LatLng(bounds.north, bounds.west),
            LatLng(bounds.north, bounds.east),
            LatLng(bounds.south, bounds.east),
            LatLng(bounds.south, bounds.west),
        )
        val source = getSourceAs<ImageSource>(RADAR)
        if (source != null) {
            source.setCoordinates(corners)
            source.setImage(bitmap)
            return
        }
        addSource(ImageSource(RADAR, corners, bitmap))
        val layer = RasterLayer(RADAR, RADAR).withProperties(
            PropertyFactory.rasterOpacity(RADAR_OPACITY),
            PropertyFactory.rasterFadeDuration(0f),
        )
        // Under the names that close the style, so they stay readable above the rain.
        val firstLabel = layers.filterNot { it.id == MARKER }.takeLastWhile { it is SymbolLayer }.firstOrNull()
        addLayerBelow(layer, firstLabel?.id ?: MARKER)
    }

    private fun Style.addMarker(color: Int) {
        addSource(GeoJsonSource(MARKER, Point.fromLngLat(place.longitude, place.latitude)))
        addLayer(
            CircleLayer(MARKER, MARKER).withProperties(
                PropertyFactory.circleRadius(6f),
                PropertyFactory.circleColor(color),
                PropertyFactory.circleStrokeColor(android.graphics.Color.WHITE),
                PropertyFactory.circleStrokeWidth(2f),
            ),
        )
    }

    /** The style prefers English names. */
    private fun Style.useRomanianNames() {
        val name = Expression.coalesce(
            Expression.get("name:ro"),
            Expression.get("name:latin"),
            Expression.get("name"),
        )
        layers.filterIsInstance<SymbolLayer>()
            .filter { it.sourceLayer in NAMED_LAYERS }
            .forEach { it.setProperties(PropertyFactory.textField(name)) }
    }

    /**
     * The dark style is nearly black, a hole in the blue night of the rest of the app, and its names
     * and borders barely show. Land, water and roads get the colors of the night sky instead.
     */
    private fun Style.brightenForNight() {
        layers.forEach { layer ->
            when {
                layer is BackgroundLayer -> layer.setProperties(PropertyFactory.backgroundColor(NIGHT_LAND))
                layer is FillLayer && layer.sourceLayer == "water" ->
                    layer.setProperties(PropertyFactory.fillColor(NIGHT_WATER))
                layer is FillLayer && layer.sourceLayer in QUIET_AREAS ->
                    layer.setProperties(PropertyFactory.fillColor(NIGHT_LAND))
                layer is LineLayer && layer.sourceLayer == "waterway" ->
                    layer.setProperties(PropertyFactory.lineColor(NIGHT_WATER))
                layer is LineLayer && layer.sourceLayer == "transportation" ->
                    layer.setProperties(PropertyFactory.lineColor(NIGHT_ROAD))
                layer is SymbolLayer && layer.sourceLayer in NAMED_LAYERS -> layer.setProperties(
                    PropertyFactory.textColor(NIGHT_NAME),
                    PropertyFactory.textHaloColor(NIGHT_HALO),
                    PropertyFactory.textHaloWidth(1.2f),
                )
                layer is LineLayer && layer.sourceLayer == "boundary" ->
                    layer.setProperties(PropertyFactory.lineColor(NIGHT_BORDER))
            }
        }
    }

    private companion object {
        const val LIGHT_STYLE = "https://tiles.openfreemap.org/styles/positron"
        const val DARK_STYLE = "https://tiles.openfreemap.org/styles/dark"
        const val RADAR = "cirrus-radar"
        const val MARKER = "cirrus-place"
        const val RADAR_OPACITY = 0.8f
        const val MIN_ZOOM = 3.0

        /** Radar has no detail beyond zoom 7. A little further still helps to find a street. */
        const val MAX_ZOOM = 10.0
        const val RECENTER_MS = 500
        val NAMED_LAYERS = setOf("place", "water_name")
        val QUIET_AREAS = setOf("landcover", "landuse")
        const val NIGHT_LAND = "#1C2735"
        const val NIGHT_WATER = "#0F1722"
        const val NIGHT_ROAD = "#2A3747"
        const val NIGHT_NAME = "#C9D3DB"
        const val NIGHT_HALO = "#141C27"
        const val NIGHT_BORDER = "#66778A"
    }
}

/** About 400 km across on a phone: enough to see what is coming, and one screen of tiles. */
private const val START_ZOOM = 6.3
private const val AWAY_DEGREES = 0.3
