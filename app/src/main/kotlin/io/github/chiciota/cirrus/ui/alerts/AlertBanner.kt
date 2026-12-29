package io.github.chiciota.cirrus.ui.alerts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.chiciota.cirrus.R
import io.github.chiciota.cirrus.domain.model.AlertLevel
import io.github.chiciota.cirrus.ui.components.AlertTriangleIcon
import io.github.chiciota.cirrus.ui.components.ChevronRightIcon
import io.github.chiciota.cirrus.ui.components.pressNudge
import io.github.chiciota.cirrus.ui.components.pressScale
import io.github.chiciota.cirrus.ui.components.sharedPanel
import io.github.chiciota.cirrus.ui.home.PlaceAlerts
import io.github.chiciota.cirrus.ui.theme.AlertBannerColors
import io.github.chiciota.cirrus.ui.theme.AtmospherePalette
import io.github.chiciota.cirrus.ui.theme.WeatherGradients

private val BannerShape = RoundedCornerShape(22.dp)

/** Key shared by the banner and the first card of the warnings screen. */
fun alertPanelKey(placeId: Long): String = "alert-$placeId"

/** The most severe official warning of a place, plus how many others there are. */
@Composable
fun AlertBanner(
    placeId: Long,
    alerts: PlaceAlerts,
    formatter: AlertFormatter,
    darkTheme: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val main = alerts.items.firstOrNull() ?: return
    val colors = WeatherGradients.alertColors(main.alert.level.code, darkTheme)
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        shape = BannerShape,
        color = colors.container,
        border = BorderStroke(1.dp, colors.border),
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interactionSource)
            .sharedPanel(alertPanelKey(placeId), BannerShape)
            .clip(BannerShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = colors.content),
                onClickLabel = stringResource(R.string.action_open_alert),
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AlertLevelBadge(main.alert.level, colors, formatter)
                Text(
                    text = formatter.hazard(main.alert.hazard),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.content,
                )
                Text(
                    text = listOfNotNull(alerts.countyName, formatter.interval(main.alert)).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.content,
                )
                val others = alerts.items.size - 1
                if (others > 0) {
                    Text(
                        text = pluralStringResource(R.plurals.alert_more, others, others),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.content,
                    )
                }
            }
            ChevronRightIcon(tint = colors.content, modifier = Modifier.pressNudge(interactionSource))
        }
    }
}

@Composable
internal fun AlertLevelBadge(
    level: AlertLevel,
    colors: AlertBannerColors,
    formatter: AlertFormatter,
) {
    Surface(shape = RoundedCornerShape(10.dp), color = colors.badge) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(start = 8.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
        ) {
            AlertTriangleIcon(tint = colors.onBadge, size = 14.dp)
            Text(
                text = formatter.level(level),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onBadge,
            )
        }
    }
}

/** Says that the source did not answer. Silence would look like "there are no warnings". */
@Composable
fun AlertsUnavailableNote(
    alerts: PlaceAlerts,
    formatter: AlertFormatter,
    palette: AtmospherePalette,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.cardSurface,
        border = BorderStroke(1.dp, palette.cardBorder),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            AlertTriangleIcon(tint = palette.onCardSecondary, size = 16.dp)
            Text(
                text = unavailableText(alerts, formatter),
                style = MaterialTheme.typography.labelMedium,
                color = palette.onCardPrimary,
            )
        }
    }
}

@Composable
internal fun unavailableText(alerts: PlaceAlerts, formatter: AlertFormatter): String =
    alerts.lastCheckedEpochSeconds
        ?.let { stringResource(R.string.alerts_unavailable_since, formatter.moment(it)) }
        ?: stringResource(R.string.alerts_unavailable)
