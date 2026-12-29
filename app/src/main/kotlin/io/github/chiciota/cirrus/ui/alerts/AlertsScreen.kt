package io.github.chiciota.cirrus.ui.alerts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.chiciota.cirrus.R
import io.github.chiciota.cirrus.domain.model.PlaceAlert
import io.github.chiciota.cirrus.domain.model.WeatherAlert
import io.github.chiciota.cirrus.domain.model.isIn
import io.github.chiciota.cirrus.ui.components.BackTopBar
import io.github.chiciota.cirrus.ui.components.SoftTextButton
import io.github.chiciota.cirrus.ui.components.fadingTopEdge
import io.github.chiciota.cirrus.ui.components.sharedPanel
import io.github.chiciota.cirrus.ui.home.HomeUiState
import io.github.chiciota.cirrus.ui.theme.AlertBannerColors
import io.github.chiciota.cirrus.ui.theme.AtmospherePalette
import io.github.chiciota.cirrus.ui.theme.LocalAtmospherePalette
import io.github.chiciota.cirrus.ui.theme.LocalIsDarkTheme
import io.github.chiciota.cirrus.ui.theme.WeatherGradients

private val PanelShape = RoundedCornerShape(28.dp)

private fun meteoalarmPage(language: String): String =
    "https://meteoalarm.org/${if (language == "ro") "ro" else "en"}/live/region/RO"

/** Every official warning of one place, with the unchanged text of the issuing service. */
@Composable
fun AlertsScreen(
    placeId: Long,
    content: HomeUiState.Content?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAtmospherePalette.current
    Column(modifier = modifier.fillMaxSize().statusBarsPadding()) {
        BackTopBar(title = content?.place?.name.orEmpty(), palette = palette, onBack = onBack)
        if (content == null) return@Column

        val alerts = content.alerts
        val formatter = rememberAlertFormatter(
            zone = content.zone,
            nowEpochSeconds = alerts.evaluatedAtEpochSeconds,
        )
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .fadingTopEdge { scrollState.value }
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp)
                .padding(top = 4.dp, bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (alerts.isUnavailable) AlertsUnavailableNote(alerts, formatter, palette)

            alerts.items.forEachIndexed { index, item ->
                AlertCard(
                    item = item,
                    countyName = alerts.countyName,
                    formatter = formatter,
                    palette = palette,
                    modifier = if (index == 0) {
                        Modifier.sharedPanel(alertPanelKey(placeId), PanelShape)
                    } else {
                        Modifier
                    },
                )
            }
            if (alerts.items.isEmpty() && !alerts.isUnavailable) {
                Text(
                    text = stringResource(R.string.alerts_none),
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.onBackdropPrimary,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 24.dp),
                )
            }
            SourceNote(formatter.language, palette)
        }
    }
}

@Composable
private fun AlertCard(
    item: PlaceAlert,
    countyName: String?,
    formatter: AlertFormatter,
    palette: AtmospherePalette,
    modifier: Modifier = Modifier,
) {
    val alert = item.alert
    val colors = WeatherGradients.alertColors(alert.level.code, LocalIsDarkTheme.current)

    Surface(
        shape = PanelShape,
        color = palette.cardSurface,
        border = BorderStroke(1.dp, colors.border),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column {
            AlertCardHeader(item, colors, formatter)
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                AlertFacts(alert, countyName, formatter, palette)
                HorizontalDivider(color = palette.cardBorder)
                AlertBody(alert, formatter, palette)
                HorizontalDivider(color = palette.cardBorder)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val source = alert.senderName
                        ?.let { stringResource(R.string.alert_source_named, it) }
                        ?: stringResource(R.string.alert_source_default)
                    val issued = stringResource(
                        R.string.alert_issued,
                        formatter.moment(alert.sentEpochSeconds),
                    )
                    listOf(source, issued).forEach { line ->
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.onCardSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AlertCardHeader(
    item: PlaceAlert,
    colors: AlertBannerColors,
    formatter: AlertFormatter,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.container)
            .padding(20.dp)
            .semantics(mergeDescendants = true) { heading() },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AlertLevelBadge(item.alert.level, colors, formatter)
        Text(
            text = formatter.hazard(item.alert.hazard),
            style = MaterialTheme.typography.headlineSmall,
            color = colors.content,
        )
        Text(
            text = formatter.status(item),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.content,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlertFacts(
    alert: WeatherAlert,
    countyName: String?,
    formatter: AlertFormatter,
    palette: AtmospherePalette,
) {
    val facts = listOfNotNull(
        stringResource(R.string.alert_from) to formatter.momentAsTitle(alert.onsetEpochSeconds),
        alert.expiresEpochSeconds?.let {
            stringResource(R.string.alert_until) to formatter.momentAsTitle(it)
        },
        countyName?.let { stringResource(R.string.alert_area) to it },
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        facts.forEach { (label, value) ->
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.semantics(mergeDescendants = true) {},
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.onCardSecondary,
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.onCardPrimary,
                )
            }
        }
    }
}

@Composable
private fun AlertBody(
    alert: WeatherAlert,
    formatter: AlertFormatter,
    palette: AtmospherePalette,
) {
    val text = alert.textFor(formatter.language)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (text == null) {
            Text(
                text = stringResource(R.string.alert_no_text),
                style = MaterialTheme.typography.bodyLarge,
                color = palette.onCardPrimary,
            )
            return@Column
        }
        text.headline?.takeIf { it != text.description }?.let {
            Text(text = it, style = MaterialTheme.typography.titleMedium, color = palette.onCardPrimary)
        }
        text.description?.let {
            Text(text = it, style = MaterialTheme.typography.bodyLarge, color = palette.onCardPrimary)
        }
        text.instruction?.let {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.alert_instruction_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.onCardPrimary,
                    modifier = Modifier.semantics { heading() },
                )
                Text(text = it, style = MaterialTheme.typography.bodyLarge, color = palette.onCardPrimary)
            }
        }
        val tag = text.languageTag
        if (tag != null && !text.isIn(formatter.language)) {
            Text(
                text = stringResource(R.string.alert_original_language, formatter.languageName(tag)),
                style = MaterialTheme.typography.bodySmall,
                color = palette.onCardSecondary,
            )
        }
    }
}

@Composable
private fun SourceNote(language: String, palette: AtmospherePalette) {
    val uriHandler = LocalUriHandler.current
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = stringResource(R.string.alerts_source_note),
            style = MaterialTheme.typography.bodyMedium,
            color = palette.onBackdropSecondary,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        SoftTextButton(
            onClick = { runCatching { uriHandler.openUri(meteoalarmPage(language)) } },
            contentPadding = PaddingValues(horizontal = 4.dp),
        ) {
            Text(
                text = stringResource(R.string.alerts_open_source),
                style = MaterialTheme.typography.labelLarge,
                color = palette.accent,
            )
        }
    }
}
