package io.github.chiciota.cirrus.ui.places

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chiciota.cirrus.R
import io.github.chiciota.cirrus.domain.UnitConversions
import io.github.chiciota.cirrus.domain.model.GeocodingPlace
import io.github.chiciota.cirrus.domain.model.SavedPlace
import io.github.chiciota.cirrus.ui.components.BackTopBar
import io.github.chiciota.cirrus.ui.components.ChevronDownIcon
import io.github.chiciota.cirrus.ui.components.ChevronUpIcon
import io.github.chiciota.cirrus.ui.components.DeleteIcon
import io.github.chiciota.cirrus.ui.components.LocationPinIcon
import io.github.chiciota.cirrus.ui.components.WeatherConditionIcon
import io.github.chiciota.cirrus.ui.components.fadingTopEdge
import io.github.chiciota.cirrus.ui.components.glidingItem
import io.github.chiciota.cirrus.ui.components.scrolledPixels
import io.github.chiciota.cirrus.ui.theme.AtmospherePalette
import io.github.chiciota.cirrus.ui.theme.LocalAtmospherePalette
import io.github.chiciota.cirrus.ui.theme.LocalIsDarkTheme
import io.github.chiciota.cirrus.ui.theme.WeatherGradients
import kotlin.math.roundToInt

@Composable
fun PlacesScreen(
    uiState: PlacesUiState,
    onBack: () -> Unit,
    onQueryChanged: (String) -> Unit,
    onSelectSearchResult: (GeocodingPlace) -> Unit,
    onSelectSavedPlace: (Long) -> Unit,
    onMoveUp: (Int) -> Unit,
    onMoveDown: (Int) -> Unit,
    removedPlace: SavedPlace?,
    onDeletePlace: (Long) -> Unit,
    onUndoDelete: () -> Unit,
    onRemovalSettled: () -> Unit,
    onRequestCurrentLocation: (fallbackName: String) -> Unit,
    onPermissionDenied: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAtmospherePalette.current
    val fallbackLocationName = stringResource(R.string.location_current_fallback)

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onRequestCurrentLocation(fallbackLocationName)
        } else {
            onPermissionDenied()
        }
    }

    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val searchLabel = stringResource(R.string.places_search_placeholder)
    val keyboard = LocalSoftwareKeyboardController.current

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding(),
        ) {
            BackTopBar(title = stringResource(R.string.places_title), palette = palette, onBack = onBack)

            val listState = rememberLazyListState()
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().fadingTopEdge { listState.scrolledPixels() },
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 8.dp,
                    bottom = 24.dp + navigationBar,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "search_input") {
                    OutlinedTextField(
                        value = uiState.query,
                        onValueChange = onQueryChanged,
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = searchLabel,
                                color = palette.onCardSecondary,
                            )
                        },
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = palette.cardSurface,
                            unfocusedContainerColor = palette.cardSurface,
                            focusedTextColor = palette.onCardPrimary,
                            unfocusedTextColor = palette.onCardPrimary,
                            focusedBorderColor = palette.accent,
                            unfocusedBorderColor = palette.cardBorder,
                            cursorColor = palette.accent,
                        ),
                        trailingIcon = if (uiState.query.isEmpty()) {
                            null
                        } else {
                            { ClearSearchButton(palette) { onQueryChanged("") } }
                        },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Search,
                        ),
                        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { contentDescription = searchLabel },
                    )
                }

                item(key = "current_location_btn") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = {
                                permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                            },
                            enabled = !uiState.isLocating,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = palette.cardSurface,
                                contentColor = palette.onCardPrimary,
                            ),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp),
                        ) {
                            LocationPinIcon(tint = palette.accent)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (uiState.isLocating) {
                                    stringResource(R.string.location_locating)
                                } else {
                                    stringResource(R.string.action_use_current_location)
                                },
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }

                        uiState.locationError?.let { errorKind ->
                            val msgRes = when (errorKind) {
                                LocationErrorKind.PERMISSION_DENIED -> R.string.location_permission_denied
                                LocationErrorKind.LOCATION_DISABLED -> R.string.location_disabled
                                LocationErrorKind.UNAVAILABLE -> R.string.location_unavailable
                            }
                            Text(
                                text = stringResource(msgRes),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onBackdropSecondary,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                    }
                }

                // Live search results
                if (uiState.query.trim().length >= 2) {
                    when {
                        uiState.isSearching -> item(key = "searching") {
                            Text(
                                text = stringResource(R.string.places_searching),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onBackdropSecondary,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }

                        uiState.searchError -> item(key = "search_error") {
                            Text(
                                text = stringResource(R.string.places_search_error),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onBackdropSecondary,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }

                        uiState.searchResults.isEmpty() -> item(key = "no_results") {
                            Text(
                                text = stringResource(R.string.places_no_results),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onBackdropSecondary,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        }

                        else -> items(
                            items = uiState.searchResults,
                            key = { "result_${it.id}" },
                        ) { result ->
                            SearchResultRow(
                                result = result,
                                palette = palette,
                                onClick = { onSelectSearchResult(result) },
                                modifier = glidingItem(),
                            )
                        }
                    }
                }

                // Saved favorites section
                item(key = "saved_header") {
                    Text(
                        text = stringResource(R.string.places_saved_section),
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.onBackdropSecondary,
                        modifier = glidingItem()
                            .padding(top = 8.dp)
                            .semantics { heading() },
                    )
                }

                if (uiState.savedPlaces.isEmpty() && uiState.isLoaded) {
                    item(key = "empty_saved") {
                        Text(
                            text = stringResource(R.string.places_empty_saved),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.onBackdropSecondary,
                        )
                    }
                } else {
                    itemsIndexed(
                        items = uiState.savedPlaces,
                        key = { _, item -> "saved_${item.place.id}" },
                    ) { index, preview ->
                        SavedPlaceRow(
                            preview = preview,
                            canMoveUp = index > 0,
                            canMoveDown = index < uiState.savedPlaces.lastIndex,
                            temperatureUnit = uiState.settings.temperatureUnit,
                            palette = palette,
                            onSelect = { onSelectSavedPlace(preview.place.id) },
                            onMoveUp = { onMoveUp(index) },
                            onMoveDown = { onMoveDown(index) },
                            onDelete = { onDeletePlace(preview.place.id) },
                            modifier = glidingItem(),
                        )
                    }
                }
            }
        }

        UndoRemoval(
            removedPlace = removedPlace,
            onUndo = onUndoDelete,
            onSettled = onRemovalSettled,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 8.dp),
        )
    }
}

@Composable
private fun ClearSearchButton(palette: AtmospherePalette, onClick: () -> Unit) {
    val label = stringResource(R.string.places_search_clear_cd)
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        DeleteIcon(
            tint = palette.onCardSecondary,
            modifier = Modifier.semantics { contentDescription = label },
        )
    }
}

/** One tap removes a city, so for a few seconds one tap also brings it back. */
@Composable
private fun UndoRemoval(
    removedPlace: SavedPlace?,
    onUndo: () -> Unit,
    onSettled: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hostState = remember { SnackbarHostState() }
    val message = removedPlace?.let { stringResource(R.string.places_removed, it.name) }
    val undo = stringResource(R.string.action_undo)
    LaunchedEffect(removedPlace) {
        if (removedPlace == null || message == null) return@LaunchedEffect
        when (hostState.showSnackbar(message, actionLabel = undo, duration = SnackbarDuration.Long)) {
            SnackbarResult.ActionPerformed -> onUndo()
            SnackbarResult.Dismissed -> onSettled()
        }
    }

    // The colors of the other theme, so it stands out from the cards below it.
    val inverse = WeatherGradients.defaultAtmosphere(darkTheme = !LocalIsDarkTheme.current)
    SnackbarHost(hostState = hostState, modifier = modifier) { data ->
        Snackbar(
            snackbarData = data,
            shape = RoundedCornerShape(18.dp),
            containerColor = inverse.middle,
            contentColor = inverse.onBackdropPrimary,
            actionColor = inverse.accent,
        )
    }
}

@Composable
private fun SearchResultRow(
    result: GeocodingPlace,
    palette: AtmospherePalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val regionSubtitle = listOfNotNull(result.admin1, result.country)
        .filter { it.isNotBlank() }
        .joinToString(", ")

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.cardSurface,
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = result.name,
                style = MaterialTheme.typography.titleMedium,
                color = palette.onCardPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (regionSubtitle.isNotEmpty()) {
                Text(
                    text = regionSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onCardSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SavedPlaceRow(
    preview: SavedPlacePreview,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    temperatureUnit: io.github.chiciota.cirrus.domain.model.TemperatureUnit,
    palette: AtmospherePalette,
    onSelect: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = palette.cardSurface,
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onSelect),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (preview.place.isCurrentLocation) {
                        LocationPinIcon(tint = palette.accent, size = 16.dp)
                    }
                    Text(
                        text = preview.place.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.onCardPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (preview.place.isCurrentLocation) {
                    Text(
                        text = stringResource(R.string.places_current_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent,
                    )
                }
            }

            preview.currentTemperatureC?.let { tempC ->
                val converted = UnitConversions.convertTemperature(tempC, temperatureUnit).roundToInt()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    WeatherConditionIcon(
                        weatherCode = preview.weatherCode,
                        isDay = preview.isDay,
                        tint = palette.onCardPrimary,
                        accentTint = palette.accent,
                        size = 20.dp,
                    )
                    Text(
                        text = stringResource(R.string.temp_degree_value, converted),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.onCardPrimary,
                    )
                }
            }

            if (canMoveUp) {
                IconButton(onClick = onMoveUp, modifier = Modifier.size(48.dp)) {
                    val cd = stringResource(R.string.places_move_up_cd)
                    ChevronUpIcon(
                        tint = palette.onCardSecondary,
                        modifier = Modifier.semantics { contentDescription = cd },
                    )
                }
            }
            if (canMoveDown) {
                IconButton(onClick = onMoveDown, modifier = Modifier.size(48.dp)) {
                    val cd = stringResource(R.string.places_move_down_cd)
                    ChevronDownIcon(
                        tint = palette.onCardSecondary,
                        modifier = Modifier.semantics { contentDescription = cd },
                    )
                }
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                val cd = stringResource(R.string.places_delete_cd)
                DeleteIcon(
                    tint = palette.onCardSecondary,
                    modifier = Modifier.semantics { contentDescription = cd },
                )
            }
        }
    }
}
