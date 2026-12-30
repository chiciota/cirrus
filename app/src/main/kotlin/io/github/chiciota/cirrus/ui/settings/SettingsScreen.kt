package io.github.chiciota.cirrus.ui.settings

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.chiciota.cirrus.R
import io.github.chiciota.cirrus.data.local.AppLocaleManager
import io.github.chiciota.cirrus.domain.model.AppLanguage
import io.github.chiciota.cirrus.domain.model.AppSettings
import io.github.chiciota.cirrus.domain.model.PressureUnit
import io.github.chiciota.cirrus.domain.model.SavedPlace
import io.github.chiciota.cirrus.domain.model.TemperatureUnit
import io.github.chiciota.cirrus.domain.model.ThemePreference
import io.github.chiciota.cirrus.domain.model.WeatherModel
import io.github.chiciota.cirrus.domain.model.WindSpeedUnit
import io.github.chiciota.cirrus.ui.about.EntryRow
import io.github.chiciota.cirrus.ui.components.BackTopBar
import io.github.chiciota.cirrus.ui.components.SegmentedChoice
import io.github.chiciota.cirrus.ui.components.fadingTopEdge
import io.github.chiciota.cirrus.ui.components.scrolledPixels
import io.github.chiciota.cirrus.ui.theme.AtmospherePalette
import io.github.chiciota.cirrus.ui.theme.LocalAtmospherePalette

@Composable
fun SettingsScreen(
    settings: AppSettings,
    places: List<SavedPlace>,
    onBack: () -> Unit,
    onSelectLanguage: (AppLanguage, onSaved: () -> Unit) -> Unit,
    onSelectTheme: (ThemePreference) -> Unit,
    onSelectTemperatureUnit: (TemperatureUnit) -> Unit,
    onSelectWindSpeedUnit: (WindSpeedUnit) -> Unit,
    onSelectPressureUnit: (PressureUnit) -> Unit,
    onSelectWeatherModel: (WeatherModel) -> Unit,
    onChangeBackground: (BackgroundChange) -> Unit,
    onOpenWidget: () -> Unit,
    newVersion: String?,
    onSetUpdateCheck: (Boolean) -> Unit,
    onOpenReleasePage: () -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAtmospherePalette.current
    val context = LocalContext.current
    val activity = context as? Activity

    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            BackTopBar(title = stringResource(R.string.settings_title), palette = palette, onBack = onBack)

            val listState = rememberLazyListState()
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().fadingTopEdge { listState.scrolledPixels() },
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 4.dp,
                    bottom = 24.dp + navigationBar,
                ),
                verticalArrangement = Arrangement.spacedBy(28.dp),
            ) {
                // Appearance & Language
                item(key = "appearance") {
                    SettingsGroup(
                        title = stringResource(R.string.settings_section_appearance),
                        palette = palette,
                    ) {
                        ChoiceSettingBlock(
                            label = stringResource(R.string.settings_language),
                            options = listOf(
                                AppLanguage.ENGLISH to stringResource(R.string.settings_language_english),
                                AppLanguage.ROMANIAN to stringResource(R.string.settings_language_romanian),
                            ),
                            selected = settings.language,
                            palette = palette,
                            onSelect = { language ->
                                onSelectLanguage(language) {
                                    AppLocaleManager.applyLanguage(context, language, activity)
                                }
                            },
                        )

                        RowDivider(palette)

                        ChoiceSettingBlock(
                            label = stringResource(R.string.settings_theme),
                            options = listOf(
                                ThemePreference.SYSTEM to stringResource(R.string.settings_theme_system),
                                ThemePreference.LIGHT to stringResource(R.string.settings_theme_light),
                                ThemePreference.DARK to stringResource(R.string.settings_theme_dark),
                            ),
                            selected = settings.theme,
                            palette = palette,
                            onSelect = onSelectTheme,
                        )
                    }
                }

                item(key = "widget") {
                    WidgetSection(
                        palette = palette,
                        onOpenWidget = onOpenWidget,
                    )
                }

                item(key = "place") {
                    BackgroundPlaceSection(
                        background = settings.background,
                        places = places,
                        palette = palette,
                        onChange = onChangeBackground,
                    )
                }

                item(key = "notifications") {
                    NotificationsSection(
                        settings = settings,
                        palette = palette,
                        onChange = onChangeBackground,
                    )
                }

                item(key = "battery") {
                    BatterySection(palette)
                }

                // Units
                item(key = "units") {
                    SettingsGroup(
                        title = stringResource(R.string.settings_section_units),
                        palette = palette,
                    ) {
                        ChoiceSettingBlock(
                            label = stringResource(R.string.settings_unit_temperature),
                            options = listOf(
                                TemperatureUnit.CELSIUS to stringResource(R.string.unit_celsius),
                                TemperatureUnit.FAHRENHEIT to stringResource(R.string.unit_fahrenheit),
                            ),
                            selected = settings.temperatureUnit,
                            palette = palette,
                            onSelect = onSelectTemperatureUnit,
                        )

                        RowDivider(palette)

                        ChoiceSettingBlock(
                            label = stringResource(R.string.settings_unit_wind),
                            options = listOf(
                                WindSpeedUnit.KMH to stringResource(R.string.settings_unit_wind_kmh),
                                WindSpeedUnit.MS to stringResource(R.string.settings_unit_wind_ms),
                                WindSpeedUnit.MPH to stringResource(R.string.settings_unit_wind_mph),
                            ),
                            selected = settings.windSpeedUnit,
                            palette = palette,
                            onSelect = onSelectWindSpeedUnit,
                        )

                        RowDivider(palette)

                        ChoiceSettingBlock(
                            label = stringResource(R.string.settings_unit_pressure),
                            options = listOf(
                                PressureUnit.HPA to stringResource(R.string.settings_unit_pressure_hpa),
                                PressureUnit.MMHG to stringResource(R.string.settings_unit_pressure_mmhg),
                            ),
                            selected = settings.pressureUnit,
                            palette = palette,
                            onSelect = onSelectPressureUnit,
                        )
                    }
                }

                // Weather model with explanation
                item(key = "weather_model") {
                    SettingsGroup(
                        title = stringResource(R.string.settings_section_model),
                        palette = palette,
                    ) {
                        OptionRow(
                            title = stringResource(R.string.settings_model_auto),
                            description = stringResource(R.string.settings_model_auto_desc),
                            selected = settings.weatherModel == WeatherModel.AUTO,
                            palette = palette,
                            onClick = { onSelectWeatherModel(WeatherModel.AUTO) },
                        )
                        RowDivider(palette)
                        OptionRow(
                            title = stringResource(R.string.settings_model_ecmwf),
                            description = stringResource(R.string.settings_model_ecmwf_desc),
                            selected = settings.weatherModel == WeatherModel.ECMWF,
                            palette = palette,
                            onClick = { onSelectWeatherModel(WeatherModel.ECMWF) },
                        )
                        RowDivider(palette)
                        OptionRow(
                            title = stringResource(R.string.settings_model_icon),
                            description = stringResource(R.string.settings_model_icon_desc),
                            selected = settings.weatherModel == WeatherModel.ICON,
                            palette = palette,
                            onClick = { onSelectWeatherModel(WeatherModel.ICON) },
                        )
                    }
                }

                item(key = "about") {
                    SettingsGroup(
                        title = stringResource(R.string.settings_section_about),
                        palette = palette,
                    ) {
                        SwitchRow(
                            title = stringResource(R.string.settings_update_check),
                            description = stringResource(R.string.settings_update_check_desc),
                            isOn = settings.isUpdateCheckOn,
                            palette = palette,
                            onSwitch = onSetUpdateCheck,
                        )
                        if (newVersion != null) {
                            RowDivider(palette)
                            EntryRow(
                                title = stringResource(R.string.settings_update_available, newVersion),
                                text = null,
                                palette = palette,
                                onClick = onOpenReleasePage,
                            )
                        }
                        RowDivider(palette)
                        EntryRow(
                            title = stringResource(R.string.about_title),
                            text = stringResource(R.string.settings_about_desc),
                            palette = palette,
                            onClick = onOpenAbout,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SettingsGroup(
    title: String,
    palette: AtmospherePalette,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = palette.onBackdropPrimary,
            modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() },
        )
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = palette.cardSurface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

/** Starts with the text of the rows, so it separates them without cutting the card in pieces. */
@Composable
internal fun RowDivider(palette: AtmospherePalette) {
    HorizontalDivider(modifier = Modifier.padding(horizontal = 18.dp), color = palette.hairline)
}

/**
 * A label with its choices next to it, or below it when both do not fit in one line. Very large
 * text turns the choices into a list, because words would no longer fit into equal segments.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> ChoiceSettingBlock(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    palette: AtmospherePalette,
    onSelect: (T) -> Unit,
) {
    val title: @Composable (Modifier) -> Unit = { modifier ->
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = palette.onCardPrimary,
            modifier = modifier,
        )
    }
    if (LocalDensity.current.fontScale >= LIST_FONT_SCALE) {
        Column(modifier = Modifier.fillMaxWidth().padding(top = 14.dp).selectableGroup()) {
            title(Modifier.padding(horizontal = 18.dp))
            options.forEach { (value, text) ->
                OptionRow(text, description = null, value == selected, palette) { onSelect(value) }
            }
        }
    } else {
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(2.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            title(Modifier.padding(top = 6.dp, bottom = 6.dp, end = 16.dp))
            SegmentedChoice(
                options = options.map { it.second },
                selectedIndex = options.indexOfFirst { it.first == selected }.coerceAtLeast(0),
                onSelect = { onSelect(options[it].first) },
                palette = palette,
                modifier = Modifier.width(IntrinsicSize.Max),
            )
        }
    }
}

private const val LIST_FONT_SCALE = 1.5f

@Composable
internal fun OptionRow(
    title: String,
    description: String?,
    selected: Boolean,
    palette: AtmospherePalette,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            modifier = Modifier.size(24.dp),
            colors = RadioButtonDefaults.colors(
                selectedColor = palette.accent,
                unselectedColor = palette.onCardSecondary,
            ),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.onCardPrimary,
            )
            if (description != null) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onCardSecondary,
                )
            }
        }
    }
}
