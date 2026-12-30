package io.github.chiciota.cirrus.ui.navigation

import androidx.navigation3.runtime.NavKey
import io.github.chiciota.cirrus.domain.model.MetricKind
import kotlinx.serialization.Serializable

@Serializable
sealed interface CirrusDestination : NavKey {
    @Serializable
    data object Home : CirrusDestination

    @Serializable
    data object Places : CirrusDestination

    @Serializable
    data object Settings : CirrusDestination

    @Serializable
    data object Widget : CirrusDestination

    @Serializable
    data object About : CirrusDestination

    @Serializable
    data object Licenses : CirrusDestination

    @Serializable
    data class MetricDetail(
        val placeId: Long,
        val kind: MetricKind,
        val startsWithDays: Boolean = false,
    ) : CirrusDestination

    @Serializable
    data class Alerts(val placeId: Long) : CirrusDestination

    @Serializable
    data class Radar(val placeId: Long) : CirrusDestination
}
