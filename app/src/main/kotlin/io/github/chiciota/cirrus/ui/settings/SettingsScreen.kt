package io.github.chiciota.cirrus.ui.settings

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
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
import io.github.chiciota.cirrus.ui.components.BackArrowIcon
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
    newVersion: String?,
    onSetUpdateCheck: (Boolean) -> Unit,
    onOpenReleasePage: () -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAtmospherePalette.current
    val context = LocalContext.current
    val activity = context as? Activity

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    val cd = stringResource(R.string.nav_back_cd)
                    BackArrowIcon(
                        tint = palette.onBackdropPrimary,
                        modifier = Modifier.semantics { contentDescription = cd },
                    )
                }
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.onBackdropPrimary,
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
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

                        HorizontalDivider(color = palette.cardBorder)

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

                        HorizontalDivider(color = palette.cardBorder)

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

                        HorizontalDivider(color = palette.cardBorder)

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
                        HorizontalDivider(color = palette.cardBorder)
                        OptionRow(
                            title = stringResource(R.string.settings_model_ecmwf),
                            description = stringResource(R.string.settings_model_ecmwf_desc),
                            selected = settings.weatherModel == WeatherModel.ECMWF,
                            palette = palette,
                            onClick = { onSelectWeatherModel(WeatherModel.ECMWF) },
                        )
                        HorizontalDivider(color = palette.cardBorder)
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
                            HorizontalDivider(color = palette.cardBorder)
                            SettingsAction(
                                text = stringResource(R.string.settings_update_available, newVersion),
                                palette = palette,
                                onClick = onOpenReleasePage,
                            )
                        }
                        HorizontalDivider(color = palette.cardBorder)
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
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = palette.onBackdropSecondary,
            modifier = Modifier.semantics { heading() },
        )
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = palette.cardSurface,
            border = BorderStroke(1.dp, palette.cardBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> ChoiceSettingBlock(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    palette: AtmospherePalette,
    onSelect: (T) -> Unit,
) {
    val selectedContent = palette.onAccent

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = palette.onCardPrimary,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { (value, text) ->
                val isSelected = value == selected
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelect(value) },
                    label = {
                        Text(
                            text = text,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color.Transparent,
                        labelColor = palette.onCardPrimary,
                        selectedContainerColor = palette.accent,
                        selectedLabelColor = selectedContent,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = palette.cardBorder,
                        selectedBorderColor = palette.accent,
                    ),
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
    }
}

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
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            modifier = Modifier.size(48.dp),
            colors = RadioButtonDefaults.colors(
                selectedColor = palette.accent,
                unselectedColor = palette.onCardSecondary,
            ),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(top = 10.dp, end = 6.dp),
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
