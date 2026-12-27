package io.github.chiciota.cirrus.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
sealed interface CirrusDestination : NavKey {
    @Serializable
    data object Home : CirrusDestination

    @Serializable
    data object Places : CirrusDestination

    @Serializable
    data object Settings : CirrusDestination
}
