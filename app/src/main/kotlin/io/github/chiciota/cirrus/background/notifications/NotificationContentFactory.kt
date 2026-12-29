package io.github.chiciota.cirrus.background.notifications

import android.content.Context
import android.content.res.Resources
import androidx.compose.ui.graphics.toArgb
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.chiciota.cirrus.R
import io.github.chiciota.cirrus.background.LaunchTarget
import io.github.chiciota.cirrus.data.local.AppLocaleManager
import io.github.chiciota.cirrus.domain.SummaryEngine
import io.github.chiciota.cirrus.domain.model.AppSettings
import io.github.chiciota.cirrus.domain.model.PlaceAlert
import io.github.chiciota.cirrus.domain.model.PrecipitationType
import io.github.chiciota.cirrus.domain.model.SavedPlace
import io.github.chiciota.cirrus.domain.model.ThresholdEvent
import io.github.chiciota.cirrus.domain.model.ThresholdKind
import io.github.chiciota.cirrus.domain.model.WeatherForecast
import io.github.chiciota.cirrus.ui.alerts.AlertDay
import io.github.chiciota.cirrus.ui.alerts.AlertFormatter
import io.github.chiciota.cirrus.ui.alerts.alertDay
import io.github.chiciota.cirrus.ui.components.SummaryFormatter
import io.github.chiciota.cirrus.ui.components.WeatherFormatter
import io.github.chiciota.cirrus.ui.theme.WeatherGradients
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import javax.inject.Inject

/** Where and when a notification is written: the city, its time zone and the user's settings. */
data class NotificationScope(
    val place: SavedPlace,
    val zone: ZoneId,
    val settings: AppSettings,
    val nowEpochSeconds: Long,
    val countyName: String? = null,
)

interface NotificationContentFactory {
    fun threshold(event: ThresholdEvent, scope: NotificationScope): NotificationContent

    fun official(alert: PlaceAlert, scope: NotificationScope): NotificationContent

    fun morning(
        forecast: WeatherForecast,
        alerts: List<PlaceAlert>,
        isOutdated: Boolean,
        scope: NotificationScope,
    ): NotificationContent
}

/** Writes every notification in the language chosen in the app, whatever the phone uses. */
class LocalizedNotificationContentFactory @Inject constructor(
    @ApplicationContext private val appContext: Context,
) : NotificationContentFactory {

    override fun threshold(event: ThresholdEvent, scope: NotificationScope): NotificationContent {
        val text = Texts(scope)
        val until = text.until(event.endEpochSeconds)
        val details = when (event.kind) {
            ThresholdKind.RAIN -> listOfNotNull(
                text.string(R.string.notify_rain_peak, text.weather.millimeters(event.peak)),
                event.maxProbabilityPercent?.let(text.weather::percent),
            )

            ThresholdKind.FROST -> listOf(
                text.string(R.string.notify_frost_peak, text.weather.temperature(event.peak)),
            )

            ThresholdKind.WIND -> listOf(
                text.string(R.string.notify_wind_peak, text.weather.wind(event.peak)),
            )
        }
        val body = text.join(listOf(scope.place.name, until) + details)
        return NotificationContent(
            channel = CirrusChannel.THRESHOLDS,
            title = thresholdTitle(event, text, scope.nowEpochSeconds),
            text = body,
            expandedText = body,
            target = LaunchTarget(scope.place.id),
            expiresAtEpochSeconds = event.endEpochSeconds,
        )
    }

    private fun thresholdTitle(event: ThresholdEvent, text: Texts, now: Long): String {
        val (fromRes, nowRes) = when (event.kind) {
            ThresholdKind.RAIN -> when (event.precipitationType) {
                PrecipitationType.THUNDERSTORM -> R.string.notify_storm_from to R.string.notify_storm_now
                PrecipitationType.FREEZING_RAIN -> R.string.notify_ice_from to R.string.notify_ice_now
                PrecipitationType.SNOW -> R.string.notify_snow_from to R.string.notify_snow_now
                PrecipitationType.RAIN, null -> R.string.notify_rain_from to R.string.notify_rain_now
            }

            // Ground frost forms while the air two metres up is still slightly above zero.
            ThresholdKind.FROST -> if (event.peak > 0.0) {
                R.string.notify_ground_frost_from to R.string.notify_ground_frost_now
            } else {
                R.string.notify_frost_from to R.string.notify_frost_now
            }

            ThresholdKind.WIND -> R.string.notify_wind_from to R.string.notify_wind_now
        }
        return if (event.isInProgress(now)) {
            text.string(nowRes)
        } else {
            // At most twelve hours away, so the hour alone is clear.
            text.string(fromRes, text.alerts.time(event.startEpochSeconds))
        }
    }

    override fun official(alert: PlaceAlert, scope: NotificationScope): NotificationContent {
        val text = Texts(scope)
        val body = text.join(listOfNotNull(scope.countyName ?: scope.place.name, text.alerts.interval(alert.alert)))
        val description = alert.alert.textFor(text.alerts.language)?.description
        return NotificationContent(
            channel = CirrusChannel.OFFICIAL,
            title = text.officialTitle(alert),
            text = body,
            expandedText = listOfNotNull(body, description).joinToString("\n"),
            target = LaunchTarget(scope.place.id, opensAlerts = true),
            expiresAtEpochSeconds = alert.alert.expiresEpochSeconds
                ?: (alert.alert.onsetEpochSeconds + DAY_SECONDS),
            accentArgb = WeatherGradients.alertColors(alert.alert.level.code, darkTheme = false).badge.toArgb(),
        )
    }

    override fun morning(
        forecast: WeatherForecast,
        alerts: List<PlaceAlert>,
        isOutdated: Boolean,
        scope: NotificationScope,
    ): NotificationContent {
        val text = Texts(scope)
        val today = Instant.ofEpochSecond(scope.nowEpochSeconds).atZone(scope.zone).toLocalDate().toString()
        val day = forecast.daily.firstOrNull { it.dateIso == today }
        val temperatures = if (day?.temperatureMinC != null && day.temperatureMaxC != null) {
            text.string(
                R.string.notify_low_high,
                text.weather.temperature(day.temperatureMinC),
                text.weather.temperature(day.temperatureMaxC),
            )
        } else {
            null
        }
        val summary = SummaryFormatter.format(
            context = text.context,
            summary = SummaryEngine.generate(forecast, scope.nowEpochSeconds),
            temperatureUnit = scope.settings.temperatureUnit,
            locale = text.locale,
        )
        val warnings = alerts.map { alert ->
            text.join(listOf(text.officialTitle(alert), text.alerts.interval(alert.alert)))
        }
        val age = if (isOutdated) {
            text.string(R.string.notify_forecast_from, text.alerts.moment(forecast.fetchedAtEpochMillis / 1_000L))
        } else {
            null
        }
        return NotificationContent(
            channel = CirrusChannel.MORNING,
            title = text.join(listOfNotNull(scope.place.name, temperatures)),
            text = summary,
            expandedText = (listOf(summary) + warnings + listOfNotNull(age)).joinToString("\n"),
            target = LaunchTarget(scope.place.id),
            expiresAtEpochSeconds = scope.nowEpochSeconds + MORNING_VISIBLE_SECONDS,
        )
    }

    private inner class Texts(scope: NotificationScope) {
        private val zone = scope.zone
        private val now = scope.nowEpochSeconds
        val context: Context = AppLocaleManager.localizedContext(appContext, scope.settings.language)
        private val resources: Resources = context.resources
        val locale: Locale = Locale.forLanguageTag(scope.settings.language.tag)
        val weather = WeatherFormatter(resources, scope.settings, locale)
        val alerts = AlertFormatter(resources, locale, scope.zone, scope.nowEpochSeconds)

        fun string(id: Int, vararg arguments: Any): String = resources.getString(id, *arguments)

        fun join(parts: List<String>): String = parts.joinToString(" · ")

        fun until(epochSeconds: Long): String =
            if (alertDay(epochSeconds, now, zone) == AlertDay.TODAY) {
                string(R.string.notify_until_time, alerts.time(epochSeconds))
            } else {
                string(R.string.notify_until_day, alerts.moment(epochSeconds))
            }

        fun officialTitle(alert: PlaceAlert): String = string(
            R.string.notify_official_title,
            alerts.level(alert.alert.level),
            alerts.hazard(alert.alert.hazard),
        )
    }

    private companion object {
        const val DAY_SECONDS = 24L * 3_600L
        const val MORNING_VISIBLE_SECONDS = 12L * 3_600L
    }
}
