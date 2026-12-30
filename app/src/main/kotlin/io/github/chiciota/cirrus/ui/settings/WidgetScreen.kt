package io.github.chiciota.cirrus.ui.settings

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chiciota.cirrus.R
import io.github.chiciota.cirrus.domain.model.AppSettings
import io.github.chiciota.cirrus.domain.model.ThemePreference
import io.github.chiciota.cirrus.domain.model.TimeOfDayBucket
import io.github.chiciota.cirrus.domain.model.WeatherAtmosphere
import io.github.chiciota.cirrus.domain.model.WeatherVisualGroup
import io.github.chiciota.cirrus.domain.model.WidgetBackground
import io.github.chiciota.cirrus.ui.components.BackTopBar
import io.github.chiciota.cirrus.ui.components.ChevronRightIcon
import io.github.chiciota.cirrus.ui.components.SegmentedChoice
import io.github.chiciota.cirrus.ui.components.SummaryFormatter
import io.github.chiciota.cirrus.ui.components.WeatherConditionIcon
import io.github.chiciota.cirrus.ui.components.fadingTopEdge
import io.github.chiciota.cirrus.ui.components.pressNudge
import io.github.chiciota.cirrus.ui.components.pressScale
import io.github.chiciota.cirrus.ui.components.rememberWeatherFormatter
import io.github.chiciota.cirrus.ui.components.scrolledPixels
import io.github.chiciota.cirrus.ui.home.HomeUiState
import io.github.chiciota.cirrus.ui.theme.AtmospherePalette
import io.github.chiciota.cirrus.ui.theme.LocalAtmospherePalette
import io.github.chiciota.cirrus.ui.theme.LocalIsDarkTheme
import io.github.chiciota.cirrus.ui.theme.WeatherGradients
import io.github.chiciota.cirrus.widget.CirrusWidgetReceiver
import io.github.chiciota.cirrus.widget.CompactWidgetReceiver
import io.github.chiciota.cirrus.widget.SummaryWidgetReceiver
import java.util.Locale

@Composable
fun WidgetScreen(
    settings: AppSettings,
    previewContent: HomeUiState.Content?,
    onBack: () -> Unit,
    onSelectBackground: (WidgetBackground) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAtmospherePalette.current
    val darkTheme = LocalIsDarkTheme.current
    val context = LocalContext.current
    val canPin = remember(context) { canPinWidget(context) }
    var showManualHint by rememberSaveable { mutableStateOf(!canPin) }
    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val previewData = rememberWidgetPreviewData(previewContent, settings)
    val widgetBackground = settings.background.widgetBackground

    fun requestPin(receiver: Class<out CirrusWidgetReceiver>) {
        if (!pinWidget(context, receiver)) showManualHint = true
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            BackTopBar(
                title = stringResource(R.string.widget_screen_title),
                palette = palette,
                onBack = onBack,
            )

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
                item(key = "style") {
                    SettingsGroup(
                        title = stringResource(R.string.widget_style_label),
                        palette = palette,
                    ) {
                        val options = listOf(
                            WidgetBackground.CARD to stringResource(R.string.widget_style_card),
                            WidgetBackground.TRANSLUCENT to stringResource(R.string.widget_style_translucent),
                            WidgetBackground.TRANSPARENT to stringResource(R.string.widget_style_transparent),
                        )
                        if (LocalDensity.current.fontScale >= 1.5f) {
                            Column(modifier = Modifier.fillMaxWidth().selectableGroup()) {
                                options.forEachIndexed { index, (value, text) ->
                                    if (index > 0) RowDivider(palette)
                                    OptionRow(text, description = null, value == widgetBackground, palette) {
                                        onSelectBackground(value)
                                    }
                                }
                            }
                        } else {
                            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
                                SegmentedChoice(
                                    options = options.map { it.second },
                                    selectedIndex = options.indexOfFirst { it.first == widgetBackground }.coerceAtLeast(0),
                                    onSelect = { onSelectBackground(options[it].first) },
                                    palette = palette,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        if (widgetBackground == WidgetBackground.TRANSPARENT) {
                            RowDivider(palette)
                            Text(
                                text = stringResource(R.string.widget_style_transparent_note),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onCardSecondary,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                            )
                        }
                    }
                }

                item(key = "sizes") {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(
                            text = stringResource(R.string.widget_section_choose),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.onBackdropPrimary,
                            modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() },
                        )

                        WidgetOptionCard(
                            title = stringResource(R.string.widget_compact_name),
                            note = stringResource(R.string.widget_compact_size_note),
                            palette = palette,
                            onClick = { requestPin(CompactWidgetReceiver::class.java) },
                        ) {
                            WidgetPreviewFrame(
                                theme = settings.theme,
                                darkTheme = darkTheme,
                                widgetBackground = widgetBackground,
                                modifier = Modifier.width(176.dp),
                            ) { previewPalette, isTransparent, useDark ->
                                CompactWidgetPreview(previewData, previewPalette, isTransparent, useDark)
                            }
                        }

                        WidgetOptionCard(
                            title = stringResource(R.string.widget_summary_name),
                            note = stringResource(R.string.widget_summary_size_note),
                            palette = palette,
                            onClick = { requestPin(SummaryWidgetReceiver::class.java) },
                        ) {
                            WidgetPreviewFrame(
                                theme = settings.theme,
                                darkTheme = darkTheme,
                                widgetBackground = widgetBackground,
                                modifier = Modifier.fillMaxWidth(),
                            ) { previewPalette, isTransparent, useDark ->
                                SummaryWidgetPreview(previewData, previewPalette, isTransparent, useDark)
                            }
                        }
                    }
                }

                if (showManualHint) {
                    item(key = "manual_hint") {
                        Text(
                            text = stringResource(R.string.widget_pin_manual_note),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.onBackdropSecondary,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

private data class WidgetPreviewHour(
    val hourLabel: String,
    val temperatureLabel: String,
    val weatherCode: Int?,
    val isDay: Boolean,
)

private data class WidgetPreviewData(
    val city: String,
    val temperature: String,
    val weatherCode: Int?,
    val isDay: Boolean,
    val summary: String,
    val hours: List<WidgetPreviewHour>,
)

@Composable
private fun rememberWidgetPreviewData(
    content: HomeUiState.Content?,
    settings: AppSettings,
): WidgetPreviewData {
    val context = LocalContext.current
    val formatter = rememberWeatherFormatter(settings)
    val locale = remember(settings.language) { Locale.forLanguageTag(settings.language.tag) }

    if (content != null) {
        val summary = remember(content.summary, settings.temperatureUnit, settings.language) {
            SummaryFormatter.format(context, content.summary, settings.temperatureUnit, locale)
        }
        val hours = content.hourly.drop(1).take(5).map { hour ->
            WidgetPreviewHour(
                hourLabel = formatter.hour(hour.hourOfDay),
                temperatureLabel = formatter.temperature(hour.temperatureC),
                weatherCode = hour.weatherCode,
                isDay = hour.isDay,
            )
        }
        return WidgetPreviewData(
            city = content.place.name,
            temperature = formatter.temperature(content.currentTemperatureC),
            weatherCode = content.currentWeatherCode,
            isDay = content.isDay,
            summary = summary,
            hours = hours,
        )
    }

    return WidgetPreviewData(
        city = stringResource(R.string.widget_preview_city),
        temperature = stringResource(R.string.widget_preview_temperature),
        weatherCode = 2,
        isDay = true,
        summary = stringResource(R.string.widget_preview_summary),
        hours = listOf(
            WidgetPreviewHour(
                stringResource(R.string.widget_preview_hour_1),
                stringResource(R.string.widget_preview_temperature_1),
                weatherCode = 2,
                isDay = true,
            ),
            WidgetPreviewHour(
                stringResource(R.string.widget_preview_hour_2),
                stringResource(R.string.widget_preview_temperature_2),
                weatherCode = 2,
                isDay = true,
            ),
            WidgetPreviewHour(
                stringResource(R.string.widget_preview_hour_3),
                stringResource(R.string.widget_preview_temperature_3),
                weatherCode = 1,
                isDay = true,
            ),
            WidgetPreviewHour(
                stringResource(R.string.widget_preview_hour_4),
                stringResource(R.string.widget_preview_temperature_4),
                weatherCode = 3,
                isDay = true,
            ),
            WidgetPreviewHour(
                stringResource(R.string.widget_preview_hour_5),
                stringResource(R.string.widget_preview_temperature_5),
                weatherCode = 61,
                isDay = true,
            ),
        ),
    )
}

@Composable
private fun WidgetOptionCard(
    title: String,
    note: String,
    palette: AtmospherePalette,
    onClick: () -> Unit,
    preview: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val addLabel = stringResource(R.string.widget_pin_action)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(interactionSource)
            .clip(RoundedCornerShape(22.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.foundation.LocalIndication.current,
                role = Role.Button,
                onClickLabel = addLabel,
                onClick = onClick,
            )
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = "$title, $note"
            },
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clearAndSetSemantics {}
                .padding(top = 6.dp, start = 4.dp, end = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            preview()
        }

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = palette.cardSurface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.onCardPrimary,
                    )
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onCardSecondary,
                    )
                }
                Text(
                    text = addLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.onCardPrimary,
                )
                ChevronRightIcon(
                    tint = palette.onCardSecondary,
                    modifier = Modifier.pressNudge(interactionSource),
                )
            }
        }
    }
}

@Composable
private fun WidgetPreviewFrame(
    theme: ThemePreference,
    darkTheme: Boolean,
    widgetBackground: WidgetBackground,
    modifier: Modifier = Modifier,
    content: @Composable (palette: AtmospherePalette, isTransparent: Boolean, useDark: Boolean) -> Unit,
) {
    val useDark = when {
        widgetBackground == WidgetBackground.TRANSPARENT -> theme != ThemePreference.LIGHT
        theme == ThemePreference.LIGHT -> false
        theme == ThemePreference.DARK -> true
        else -> darkTheme
    }
    val previewPalette = remember(useDark) {
        if (useDark) {
            WeatherGradients.defaultAtmosphere(darkTheme = true)
        } else {
            WeatherGradients.paletteFor(
                WeatherAtmosphere(WeatherVisualGroup.CLOUDY, TimeOfDayBucket.DAY),
                darkTheme = false,
            )
        }
    }

    val shape = RoundedCornerShape(24.dp)
    val frameModifier = when (widgetBackground) {
        WidgetBackground.CARD -> modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(previewPalette.top, previewPalette.middle, previewPalette.bottom),
                ),
            )

        WidgetBackground.TRANSLUCENT -> modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        previewPalette.middle.copy(alpha = 0.72f),
                        previewPalette.bottom.copy(alpha = 0.72f),
                    ),
                ),
            )

        WidgetBackground.TRANSPARENT -> modifier
            .background(
                Brush.radialGradient(
                    colors = if (useDark) {
                        listOf(Color(0x56000000), Color(0x28000000), Color.Transparent)
                    } else {
                        listOf(Color(0x56FFFFFF), Color(0x28FFFFFF), Color.Transparent)
                    },
                ),
                shape = shape,
            )
    }

    val border = if (widgetBackground == WidgetBackground.TRANSLUCENT) {
        BorderStroke(1.dp, Color.White.copy(alpha = if (useDark) 0.16f else 0.28f))
    } else {
        null
    }

    Surface(
        shape = shape,
        color = Color.Transparent,
        border = border,
        modifier = frameModifier,
    ) {
        content(previewPalette, widgetBackground == WidgetBackground.TRANSPARENT, useDark)
    }
}

@Composable
private fun CompactWidgetPreview(
    data: WidgetPreviewData,
    palette: AtmospherePalette,
    isTransparent: Boolean,
    useDark: Boolean,
) {
    val primary = if (isTransparent && useDark) Color.White else palette.onBackdropPrimary
    val secondary = if (isTransparent && useDark) Color(0xFFE8EEF2) else palette.onBackdropSecondary
    Column(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            WeatherConditionIcon(
                weatherCode = data.weatherCode,
                isDay = data.isDay,
                inks = palette.weather,
                size = 32.dp,
            )
            Text(
                text = data.temperature,
                style = MaterialTheme.typography.headlineMedium,
                color = primary,
                maxLines = 1,
            )
        }
        Text(
            text = data.city,
            style = MaterialTheme.typography.labelMedium,
            color = secondary,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SummaryWidgetPreview(
    data: WidgetPreviewData,
    palette: AtmospherePalette,
    isTransparent: Boolean,
    useDark: Boolean,
) {
    val isDarkTransparent = isTransparent && useDark
    val primary = if (isDarkTransparent) Color.White else palette.onBackdropPrimary
    val secondary = if (isDarkTransparent) Color(0xFFE8EEF2) else palette.onBackdropSecondary
    val secondaryWeight = if (isTransparent) FontWeight.Medium else FontWeight.Normal
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WeatherConditionIcon(
                weatherCode = data.weatherCode,
                isDay = data.isDay,
                inks = palette.weather,
                size = 38.dp,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = data.temperature,
                style = MaterialTheme.typography.headlineLarge,
                color = primary,
                maxLines = 1,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = data.city,
                    style = MaterialTheme.typography.titleSmall,
                    color = primary,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = data.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = secondary,
                    fontWeight = secondaryWeight,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (data.hours.isNotEmpty()) {
            Row(modifier = Modifier.fillMaxWidth()) {
                data.hours.forEach { hour ->
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = hour.hourLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = secondary,
                            fontWeight = secondaryWeight,
                            maxLines = 1,
                        )
                        WeatherConditionIcon(
                            weatherCode = hour.weatherCode,
                            isDay = hour.isDay,
                            inks = palette.weather,
                            size = 24.dp,
                        )
                        Text(
                            text = hour.temperatureLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = primary,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

private fun canPinWidget(context: Context): Boolean =
    AppWidgetManager.getInstance(context)?.isRequestPinAppWidgetSupported == true

private fun pinWidget(context: Context, receiver: Class<out CirrusWidgetReceiver>): Boolean =
    AppWidgetManager.getInstance(context)
        ?.requestPinAppWidget(ComponentName(context, receiver), null, null) == true
