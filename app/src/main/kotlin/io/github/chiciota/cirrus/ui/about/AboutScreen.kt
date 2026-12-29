package io.github.chiciota.cirrus.ui.about

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.chiciota.cirrus.BuildConfig
import io.github.chiciota.cirrus.R
import io.github.chiciota.cirrus.ui.components.AlertTriangleIcon
import io.github.chiciota.cirrus.ui.components.BackTopBar
import io.github.chiciota.cirrus.ui.components.ChevronRightIcon
import io.github.chiciota.cirrus.ui.components.fadingTopEdge
import io.github.chiciota.cirrus.ui.components.pressNudge
import io.github.chiciota.cirrus.ui.components.scrolledPixels
import io.github.chiciota.cirrus.ui.settings.SettingsGroup
import io.github.chiciota.cirrus.ui.theme.AtmospherePalette
import io.github.chiciota.cirrus.ui.theme.LocalAtmospherePalette

private class Entry(val title: Int, val text: Int, val url: String? = null)

private val DataSources = listOf(
    Entry(R.string.about_source_open_meteo, R.string.about_source_open_meteo_text, "https://open-meteo.com/"),
    Entry(R.string.about_source_cams, R.string.about_source_cams_text, "https://atmosphere.copernicus.eu/"),
    Entry(R.string.about_source_meteoalarm, R.string.about_source_meteoalarm_text, "https://meteoalarm.org/"),
    Entry(R.string.about_source_rainviewer, R.string.about_source_rainviewer_text, "https://www.rainviewer.com/"),
    Entry(R.string.about_source_map, R.string.about_source_map_text, "https://www.openstreetmap.org/copyright"),
    Entry(R.string.about_source_geoboundaries, R.string.about_source_geoboundaries_text, "https://www.geoboundaries.org/"),
)

private val DataSent = listOf(
    Entry(R.string.about_sent_open_meteo, R.string.about_sent_open_meteo_text),
    Entry(R.string.about_sent_geocoder, R.string.about_sent_geocoder_text),
    Entry(R.string.about_sent_meteoalarm, R.string.about_sent_meteoalarm_text),
    Entry(R.string.about_sent_radar, R.string.about_sent_radar_text),
    Entry(R.string.about_sent_github, R.string.about_sent_github_text),
    Entry(R.string.about_sent_backup, R.string.about_sent_backup_text),
)

private const val SOURCE_CODE_PAGE = "https://github.com/chiciota/cirrus"

/** Where the data comes from, what leaves the phone, and what the app must not be used for. */
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onOpenLicenses: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAtmospherePalette.current
    val uriHandler = LocalUriHandler.current
    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // A phone without a browser simply stays on this screen.
    val open: (String) -> Unit = { url -> runCatching { uriHandler.openUri(url) } }

    val listState = rememberLazyListState()

    Column(modifier = modifier.fillMaxSize().statusBarsPadding()) {
        BackTopBar(title = stringResource(R.string.about_title), palette = palette, onBack = onBack)
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().fadingTopEdge { listState.scrolledPixels() },
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp + navigationBar),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            item(key = "intro") { Intro(palette) }
            item(key = "safety") { SafetyNote(palette) }
            item(key = "sent") {
                EntryGroup(stringResource(R.string.about_section_sent), DataSent, palette, open)
            }
            item(key = "sources") {
                EntryGroup(stringResource(R.string.about_section_sources), DataSources, palette, open)
            }
            item(key = "code") {
                SettingsGroup(title = stringResource(R.string.about_section_code), palette = palette) {
                    EntryRow(
                        title = stringResource(R.string.about_code),
                        text = stringResource(R.string.about_code_text),
                        palette = palette,
                        onClick = { open(SOURCE_CODE_PAGE) },
                    )
                    HorizontalDivider(color = palette.cardBorder)
                    EntryRow(
                        title = stringResource(R.string.about_licenses),
                        text = stringResource(R.string.about_licenses_text),
                        palette = palette,
                        onClick = onOpenLicenses,
                    )
                }
            }
        }
    }
}

@Composable
private fun Intro(palette: AtmospherePalette) {
    Column(
        modifier = Modifier.padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.headlineMedium,
            color = palette.onBackdropPrimary,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = stringResource(R.string.about_intro),
            style = MaterialTheme.typography.bodyLarge,
            color = palette.onBackdropSecondary,
        )
    }
}

@Composable
private fun SafetyNote(palette: AtmospherePalette) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = palette.cardSurface,
        border = BorderStroke(1.dp, palette.accent),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AlertTriangleIcon(tint = palette.accent)
            Column(
                modifier = Modifier.semantics(mergeDescendants = true) {},
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.about_safety),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.onCardPrimary,
                )
                Text(
                    text = stringResource(R.string.about_safety_text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onCardSecondary,
                )
            }
        }
    }
}

@Composable
private fun EntryGroup(
    title: String,
    entries: List<Entry>,
    palette: AtmospherePalette,
    onOpen: (String) -> Unit,
) {
    SettingsGroup(title = title, palette = palette) {
        entries.forEachIndexed { index, entry ->
            if (index > 0) HorizontalDivider(color = palette.cardBorder)
            EntryRow(
                title = stringResource(entry.title),
                text = stringResource(entry.text),
                palette = palette,
                onClick = entry.url?.let { url -> { onOpen(url) } },
            )
        }
    }
}

@Composable
internal fun EntryRow(
    title: String,
    text: String,
    palette: AtmospherePalette,
    onClick: (() -> Unit)?,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val interaction = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            role = Role.Button,
            onClick = onClick,
        )
    } else {
        Modifier.semantics(mergeDescendants = true) {}
    }
    Row(
        modifier = interaction
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = palette.onCardPrimary)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = palette.onCardSecondary)
        }
        if (onClick != null) {
            ChevronRightIcon(
                tint = palette.onCardSecondary,
                modifier = Modifier.pressNudge(interactionSource),
            )
        }
    }
}
