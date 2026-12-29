package io.github.chiciota.cirrus.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.chiciota.cirrus.R
import io.github.chiciota.cirrus.ui.theme.AtmospherePalette

/** Back button and title of the screens opened from a card. */
@Composable
fun BackTopBar(
    title: String,
    palette: AtmospherePalette,
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            val backLabel = stringResource(R.string.nav_back_cd)
            BackArrowIcon(
                tint = palette.onBackdropPrimary,
                modifier = Modifier.semantics { contentDescription = backLabel },
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = palette.onBackdropPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() },
        )
    }
}
