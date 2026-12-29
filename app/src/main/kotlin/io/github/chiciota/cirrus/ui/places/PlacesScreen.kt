package io.github.chiciota.cirrus.ui.places

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import io.github.chiciota.cirrus.domain.model.GeocodingPlace
import io.github.chiciota.cirrus.domain.model.SavedPlace
import io.github.chiciota.cirrus.ui.components.BackTopBar
import io.github.chiciota.cirrus.ui.components.ChevronDownIcon
import io.github.chiciota.cirrus.ui.components.ChevronUpIcon
import io.github.chiciota.cirrus.ui.components.CirrusMotion
import io.github.chiciota.cirrus.ui.components.DeleteIcon
import io.github.chiciota.cirrus.ui.components.LocationButton
import io.github.chiciota.cirrus.ui.components.LocationPinIcon
import io.github.chiciota.cirrus.ui.components.SearchIcon
import io.github.chiciota.cirrus.ui.components.SoftIconButton
import io.github.chiciota.cirrus.ui.components.SoftTextButton
import io.github.chiciota.cirrus.ui.components.WeatherConditionIcon
import io.github.chiciota.cirrus.ui.components.WeatherFormatter
import io.github.chiciota.cirrus.ui.components.WmoWeatherResources
import io.github.chiciota.cirrus.ui.components.fadingTopEdge
import io.github.chiciota.cirrus.ui.components.glidingItem
import io.github.chiciota.cirrus.ui.components.pressScale
import io.github.chiciota.cirrus.ui.components.rememberWeatherFormatter
import io.github.chiciota.cirrus.ui.components.scrolledPixels
import io.github.chiciota.cirrus.ui.theme.AtmospherePalette
import io.github.chiciota.cirrus.ui.theme.CirrusDisplayFamily
import io.github.chiciota.cirrus.ui.theme.LocalAtmospherePalette
import io.github.chiciota.cirrus.ui.theme.LocalIsDarkTheme
import io.github.chiciota.cirrus.ui.theme.WeatherGradients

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
    val formatter = rememberWeatherFormatter(uiState.settings)
    var isEditing by rememberSaveable { mutableStateOf(false) }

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
                        shape = RowShape,
                        leadingIcon = { SearchIcon(tint = palette.onCardSecondary) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = palette.cardSurface,
                            unfocusedContainerColor = palette.cardSurface,
                            focusedTextColor = palette.onCardPrimary,
                            unfocusedTextColor = palette.onCardPrimary,
                            focusedBorderColor = palette.accent,
                            unfocusedBorderColor = Color.Transparent,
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
                        LocationButton(
                            isLocating = uiState.isLocating,
                            palette = palette,
                            onClick = {
                                permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                            },
                            shape = RowShape,
                            modifier = Modifier.fillMaxWidth(),
                        )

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
                    SavedHeader(
                        isEditing = isEditing,
                        canEdit = uiState.savedPlaces.isNotEmpty(),
                        palette = palette,
                        onToggleEditing = { isEditing = !isEditing },
                        modifier = glidingItem(),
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
                            isEditing = isEditing,
                            formatter = formatter,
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
    SoftIconButton(onClick = onClick) {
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
            shape = RowShape,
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
    val interactionSource = remember { MutableInteractionSource() }
    val regionSubtitle = listOfNotNull(result.admin1, result.country)
        .filter { it.isNotBlank() }
        .joinToString(", ")

    Surface(
        shape = RowShape,
        color = palette.cardSurface,
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interactionSource)
            .clip(RowShape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
            ),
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

/** Moving and deleting stay out of the way until they are asked for. */
@Composable
private fun SavedHeader(
    isEditing: Boolean,
    canEdit: Boolean,
    palette: AtmospherePalette,
    onToggleEditing: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = stringResource(R.string.places_saved_section),
            style = MaterialTheme.typography.titleLarge,
            color = palette.onBackdropPrimary,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (canEdit) {
            SoftTextButton(onClick = onToggleEditing, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Text(
                    text = stringResource(if (isEditing) R.string.places_edit_done else R.string.places_edit),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.accent,
                )
            }
        }
    }
}

/** A window with the sky of that city: its colours alone already say what the weather is like. */
@Composable
private fun SavedPlaceRow(
    preview: SavedPlacePreview,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    isEditing: Boolean,
    formatter: WeatherFormatter,
    palette: AtmospherePalette,
    onSelect: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val darkTheme = LocalIsDarkTheme.current
    val sky = remember(preview.atmosphere, darkTheme, palette) {
        preview.atmosphere?.let { WeatherGradients.paletteFor(it, darkTheme) } ?: palette
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interactionSource)
            .clip(RowShape)
            .background(Brush.linearGradient(listOf(sky.top, sky.middle, sky.bottom)))
            // The veil keeps the window apart from the same weather behind it.
            .background(sky.cardSurface)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onSelect,
            )
            .heightIn(min = 88.dp)
            .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (preview.place.isCurrentLocation) {
                    val badge = stringResource(R.string.places_current_badge)
                    LocationPinIcon(
                        tint = sky.onCardPrimary,
                        modifier = Modifier.semantics { contentDescription = badge },
                    )
                }
                Text(
                    text = preview.place.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = sky.onCardPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (preview.weatherCode != null) {
                Text(
                    text = stringResource(WmoWeatherResources.descriptionRes(preview.weatherCode)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = sky.onCardSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        AnimatedContent(
            targetState = isEditing,
            transitionSpec = CirrusMotion.contentSwap(),
            contentAlignment = Alignment.CenterEnd,
            label = "placeActions",
        ) { showsActions ->
            if (showsActions) {
                PlaceActions(canMoveUp, canMoveDown, sky, onMoveUp, onMoveDown, onDelete)
            } else if (preview.currentTemperatureC != null) {
                Row(
                    modifier = Modifier.padding(end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    WeatherConditionIcon(preview.weatherCode, preview.isDay, sky.weather, size = 36.dp)
                    Text(
                        text = formatter.temperature(preview.currentTemperatureC),
                        style = MaterialTheme.typography.displaySmall.copy(fontFamily = CirrusDisplayFamily),
                        color = sky.onCardPrimary,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaceActions(
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    sky: AtmospherePalette,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
) {
    Row {
        if (canMoveUp) {
            val label = stringResource(R.string.places_move_up_cd)
            SoftIconButton(onClick = onMoveUp) {
                ChevronUpIcon(sky.onCardPrimary, Modifier.semantics { contentDescription = label })
            }
        }
        if (canMoveDown) {
            val label = stringResource(R.string.places_move_down_cd)
            SoftIconButton(onClick = onMoveDown) {
                ChevronDownIcon(sky.onCardPrimary, Modifier.semantics { contentDescription = label })
            }
        }
        val label = stringResource(R.string.places_delete_cd)
        SoftIconButton(onClick = onDelete) {
            DeleteIcon(sky.onCardPrimary, Modifier.semantics { contentDescription = label })
        }
    }
}

private val RowShape = RoundedCornerShape(22.dp)
