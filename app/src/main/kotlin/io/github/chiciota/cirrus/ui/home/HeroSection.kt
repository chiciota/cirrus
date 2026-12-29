package io.github.chiciota.cirrus.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.chiciota.cirrus.R
import io.github.chiciota.cirrus.domain.model.TemperatureUnit
import io.github.chiciota.cirrus.domain.model.WeatherSummary
import io.github.chiciota.cirrus.ui.components.SummaryFormatter
import io.github.chiciota.cirrus.ui.components.WeatherConditionIcon
import io.github.chiciota.cirrus.ui.components.WeatherFormatter
import io.github.chiciota.cirrus.ui.components.WmoWeatherResources
import io.github.chiciota.cirrus.ui.theme.AtmospherePalette
import java.util.Locale

/** The answer to "what is it like outside?", written straight on the sky. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HeroSection(
    content: HomeUiState.Content,
    temperatureUnit: TemperatureUnit,
    formatter: WeatherFormatter,
    palette: AtmospherePalette,
) {
    val temperature = formatter.temperature(content.currentTemperatureC)
    val condition = stringResource(WmoWeatherResources.descriptionRes(content.currentWeatherCode))
    val nowText = content.apparentTemperatureC
        ?.let { stringResource(R.string.home_condition_feels, condition, formatter.temperature(it)) }
        ?: condition
    val high = content.todayHighC?.let { stringResource(R.string.home_high_short, formatter.temperature(it)) }
    val low = content.todayLowC?.let { stringResource(R.string.home_low_short, formatter.temperature(it)) }
    val summary = rememberSummaryText(content.summary, temperatureUnit)
    val spoken = listOfNotNull(temperature, summary, nowText, high, low).joinToString(". ")

    Column(modifier = Modifier.clearAndSetSemantics { contentDescription = spoken }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = temperature,
                style = MaterialTheme.typography.displayLarge,
                color = palette.onBackdropPrimary,
                autoSize = TextAutoSize.StepBased(minFontSize = 48.sp, maxFontSize = 124.sp),
                maxLines = 1,
                softWrap = false,
                // Large digits carry empty space on their left. Without this they look indented.
                modifier = Modifier.weight(1f).offset(x = (-6).dp),
            )
            WeatherConditionIcon(
                weatherCode = content.currentWeatherCode,
                isDay = content.isDay,
                inks = palette.weather,
                size = 92.dp,
            )
        }
        Text(
            text = summary,
            style = MaterialTheme.typography.headlineSmall,
            color = palette.onBackdropPrimary,
            modifier = Modifier.padding(top = 4.dp),
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(top = 10.dp),
        ) {
            HeroNote(nowText, palette)
            // The pair moves to the next line together.
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                listOfNotNull(high, low).forEach { HeroNote(it, palette) }
            }
        }
    }
}

@Composable
private fun HeroNote(text: String, palette: AtmospherePalette) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = palette.onBackdropSecondary,
    )
}

@Composable
private fun rememberSummaryText(summary: WeatherSummary, temperatureUnit: TemperatureUnit): String {
    val context = LocalContext.current
    val locale = LocalResources.current.configuration.locales[0] ?: Locale.ENGLISH
    return remember(summary, temperatureUnit, locale, context) {
        SummaryFormatter.format(context, summary, temperatureUnit, locale)
    }
}
