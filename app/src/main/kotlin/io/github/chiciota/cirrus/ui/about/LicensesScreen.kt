package io.github.chiciota.cirrus.ui.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.chiciota.cirrus.R
import io.github.chiciota.cirrus.ui.components.BackTopBar
import io.github.chiciota.cirrus.ui.components.fadingTopEdge
import io.github.chiciota.cirrus.ui.components.scrolledPixels
import io.github.chiciota.cirrus.ui.theme.LocalAtmospherePalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The full license texts, unchanged and in English, as those licenses ask for. */
@Composable
fun LicensesScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalAtmospherePalette.current
    val resources = LocalResources.current
    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val paragraphs by produceState(emptyList<String>()) {
        value = withContext(Dispatchers.IO) {
            resources.openRawResource(R.raw.third_party_licenses)
                .bufferedReader()
                .use { it.readText() }
                .split("\n\n")
                .map(String::trim)
                .filter(String::isNotEmpty)
        }
    }

    val listState = rememberLazyListState()

    Column(modifier = modifier.fillMaxSize().statusBarsPadding()) {
        BackTopBar(title = stringResource(R.string.about_licenses), palette = palette, onBack = onBack)
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().fadingTopEdge { listState.scrolledPixels() },
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp + navigationBar),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(paragraphs) { paragraph ->
                if (paragraph.startsWith(HEADING)) {
                    Text(
                        text = paragraph.removePrefix(HEADING),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.onBackdropPrimary,
                        modifier = Modifier.padding(top = 20.dp).semantics { heading() },
                    )
                } else {
                    Text(
                        text = paragraph,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onBackdropSecondary,
                    )
                }
            }
        }
    }
}

private const val HEADING = "# "
