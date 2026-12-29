package io.github.chiciota.cirrus.ui.radar

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import io.github.chiciota.cirrus.R
import io.github.chiciota.cirrus.domain.model.AppLanguage
import io.github.chiciota.cirrus.domain.model.GeoBounds
import io.github.chiciota.cirrus.domain.model.SavedPlace
import io.github.chiciota.cirrus.ui.components.BackTopBar
import io.github.chiciota.cirrus.ui.components.CirrusMotion
import io.github.chiciota.cirrus.ui.components.RecenterIcon
import io.github.chiciota.cirrus.ui.components.SoftTextButton
import io.github.chiciota.cirrus.ui.components.sharedPanel
import io.github.chiciota.cirrus.ui.theme.AtmospherePalette
import io.github.chiciota.cirrus.ui.theme.LocalAtmospherePalette
import io.github.chiciota.cirrus.ui.theme.LocalIsDarkTheme
import java.time.ZoneId
import kotlinx.coroutines.delay

internal val RadarPanelShape = RoundedCornerShape(24.dp)

internal fun radarPanelKey(placeId: Long): Any = "radar-$placeId"

/** The last two hours of radar around one place. Nothing here is needed by the rest of the app. */
@Composable
fun RadarScreen(
    place: SavedPlace?,
    zone: ZoneId,
    language: AppLanguage,
    state: RadarUiState,
    isMapSupported: Boolean,
    onBack: () -> Unit,
    onAreaVisible: (GeoBounds, mapZoom: Double) -> Unit,
    onSelectFrame: (Int) -> Unit,
    onTogglePlayback: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAtmospherePalette.current
    var hasEchoes by remember { mutableStateOf(true) }

    val map: @Composable (Modifier) -> Unit = { mapModifier ->
        RadarMapPanel(
            place = place,
            language = language,
            state = state,
            isMapSupported = isMapSupported,
            palette = palette,
            onAreaVisible = onAreaVisible,
            onRetry = onRetry,
            onImageShown = { hasEchoes = it },
            modifier = mapModifier,
        )
    }
    val controls: @Composable (Modifier) -> Unit = { controlsModifier ->
        Column(modifier = controlsModifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            RadarControls(
                state = state,
                zone = zone,
                hasEchoes = hasEchoes,
                palette = palette,
                onSelectFrame = onSelectFrame,
                onTogglePlayback = onTogglePlayback,
            )
            RadarCredits(palette)
        }
    }

    Column(modifier = modifier.fillMaxSize().statusBarsPadding()) {
        BackTopBar(title = stringResource(R.string.radar_title), palette = palette, onBack = onBack)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
                .padding(bottom = 12.dp)
                .navigationBarsPadding(),
        ) {
            val controlsHeight = maxHeight * 0.6f
            if (maxWidth > maxHeight) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    map(Modifier.weight(1.4f).fillMaxHeight())
                    controls(Modifier.weight(1f).verticalScroll(rememberScrollState()))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    map(Modifier.weight(1f).fillMaxWidth())
                    controls(Modifier.heightIn(max = controlsHeight).verticalScroll(rememberScrollState()))
                }
            }
        }
    }
}

@Composable
private fun RadarMapPanel(
    place: SavedPlace?,
    language: AppLanguage,
    state: RadarUiState,
    isMapSupported: Boolean,
    palette: AtmospherePalette,
    onAreaVisible: (GeoBounds, mapZoom: Double) -> Unit,
    onRetry: () -> Unit,
    onImageShown: (hasEchoes: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val mapState = remember { RadarMapState() }
    var isMapReady by remember { mutableStateOf(false) }
    var hasMapProblem by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }

    // Starting the map takes a few frames of work, so it waits for the panel to finish opening.
    var isPanelOpen by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(PANEL_OPENING_MS)
        isPanelOpen = true
    }

    Box(
        modifier = modifier
            .sharedPanel(radarPanelKey(place?.id ?: 0L), RadarPanelShape)
            .clip(RadarPanelShape)
            .background(palette.cardSurface),
    ) {
        if (place != null && isMapSupported && isPanelOpen) {
            RadarMap(
                state = mapState,
                latitude = place.latitude,
                longitude = place.longitude,
                image = state.image,
                darkTheme = LocalIsDarkTheme.current,
                isRomanian = language == AppLanguage.ROMANIAN,
                palette = palette,
                description = stringResource(R.string.radar_map_cd, place.name),
                attempt = attempt,
                onAreaVisible = onAreaVisible,
                onMapLoaded = {
                    isMapReady = true
                    hasMapProblem = false
                },
                onMapFailed = { hasMapProblem = true },
                onImageShown = onImageShown,
                modifier = Modifier.fillMaxSize(),
            )
        }
        // Covers the empty surface until the first complete map, then fades away.
        FadingBox(isVisible = !isMapReady, modifier = Modifier.fillMaxSize()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize().background(palette.middle),
            ) {
                if (isMapSupported && !hasMapProblem) {
                    Text(
                        text = stringResource(R.string.radar_loading_map),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onBackdropSecondary,
                    )
                }
            }
        }

        val problem = when {
            !isMapSupported -> R.string.radar_map_unsupported
            hasMapProblem -> R.string.radar_map_error
            state.hasProblem -> R.string.radar_error
            else -> null
        }
        if (problem != null) {
            RadarProblem(
                text = stringResource(problem),
                canRetry = isMapSupported,
                palette = palette,
                onRetry = {
                    if (hasMapProblem) {
                        hasMapProblem = false
                        attempt++
                    }
                    onRetry()
                },
                modifier = Modifier.align(Alignment.TopCenter).padding(12.dp),
            )
        }

        FadingBox(
            isVisible = isMapReady && mapState.isAwayFromPlace,
            modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
        ) {
            val label = stringResource(R.string.radar_recenter_cd, place?.name.orEmpty())
            Surface(
                onClick = mapState::recenter,
                shape = CircleShape,
                color = palette.middle,
                border = BorderStroke(1.dp, palette.cardBorder),
                modifier = Modifier.size(48.dp).semantics { contentDescription = label },
            ) {
                Box(contentAlignment = Alignment.Center) { RecenterIcon(tint = palette.accent) }
            }
        }
    }
}

@Composable
private fun FadingBox(isVisible: Boolean, modifier: Modifier, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn(tween(CirrusMotion.FADE_IN_MS, easing = CirrusMotion.EaseOut)),
        exit = fadeOut(tween(CirrusMotion.FADE_IN_MS, easing = CirrusMotion.EaseOut)),
        modifier = modifier,
    ) {
        content()
    }
}

@Composable
private fun RadarProblem(
    text: String,
    canRetry: Boolean,
    palette: AtmospherePalette,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.middle,
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp)) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onBackdropPrimary,
                modifier = Modifier.padding(bottom = if (canRetry) 0.dp else 10.dp),
            )
            if (canRetry) {
                SoftTextButton(
                    onClick = onRetry,
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        text = stringResource(R.string.action_retry),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.accent,
                    )
                }
            }
        }
    }
}

/** Asked for by the data providers, and kept next to the map. */
@Composable
private fun RadarCredits(palette: AtmospherePalette) {
    val link = TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline))
    val radarLabel = stringResource(R.string.radar_credit_radar)
    val mapLabel = stringResource(R.string.radar_credit_map)
    Text(
        text = buildAnnotatedString {
            append(radarLabel)
            append(' ')
            withLink(LinkAnnotation.Url("https://www.rainviewer.com/", link)) { append("RainViewer") }
            append(". ")
            append(mapLabel)
            append(' ')
            withLink(LinkAnnotation.Url("https://openfreemap.org/", link)) { append("OpenFreeMap") }
            append(" © OpenMapTiles, ")
            withLink(LinkAnnotation.Url("https://www.openstreetmap.org/copyright", link)) {
                append("© OpenStreetMap")
            }
            append('.')
        },
        style = MaterialTheme.typography.labelMedium,
        color = palette.onBackdropSecondary,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

private const val PANEL_OPENING_MS = 350L
