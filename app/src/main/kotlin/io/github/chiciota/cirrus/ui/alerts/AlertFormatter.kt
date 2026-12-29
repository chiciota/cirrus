package io.github.chiciota.cirrus.ui.alerts

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import io.github.chiciota.cirrus.R
import io.github.chiciota.cirrus.domain.model.AlertHazard
import io.github.chiciota.cirrus.domain.model.AlertLevel
import io.github.chiciota.cirrus.domain.model.PlaceAlert
import io.github.chiciota.cirrus.domain.model.WeatherAlert
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** How a moment relates to today in the place's own time zone. */
internal enum class AlertDay { TODAY, TOMORROW, THIS_WEEK, OTHER }

internal fun alertDay(epochSeconds: Long, nowEpochSeconds: Long, zone: ZoneId): AlertDay {
    val today = Instant.ofEpochSecond(nowEpochSeconds).atZone(zone).toLocalDate()
    val day = Instant.ofEpochSecond(epochSeconds).atZone(zone).toLocalDate()
    return when (ChronoUnit.DAYS.between(today, day)) {
        0L -> AlertDay.TODAY
        1L -> AlertDay.TOMORROW
        in -5L..5L -> AlertDay.THIS_WEEK
        else -> AlertDay.OTHER
    }
}

/** Localized text for official warnings. Times are shown in the time zone of the place. */
class AlertFormatter(
    private val resources: Resources,
    private val locale: Locale,
    private val zone: ZoneId,
    private val nowEpochSeconds: Long,
) {
    val language: String get() = locale.language

    fun level(level: AlertLevel): String = resources.getString(
        when (level) {
            AlertLevel.YELLOW -> R.string.alert_code_yellow
            AlertLevel.ORANGE -> R.string.alert_code_orange
            AlertLevel.RED -> R.string.alert_code_red
        },
    )

    fun hazard(hazard: AlertHazard): String = resources.getString(
        when (hazard) {
            AlertHazard.WIND -> R.string.alert_hazard_wind
            AlertHazard.SNOW_ICE -> R.string.alert_hazard_snow_ice
            AlertHazard.THUNDERSTORM -> R.string.alert_hazard_thunderstorm
            AlertHazard.FOG -> R.string.alert_hazard_fog
            AlertHazard.HIGH_TEMPERATURE -> R.string.alert_hazard_high_temperature
            AlertHazard.LOW_TEMPERATURE -> R.string.alert_hazard_low_temperature
            AlertHazard.COASTAL_EVENT -> R.string.alert_hazard_coastal
            AlertHazard.FOREST_FIRE -> R.string.alert_hazard_forest_fire
            AlertHazard.AVALANCHE -> R.string.alert_hazard_avalanche
            AlertHazard.RAIN -> R.string.alert_hazard_rain
            AlertHazard.FLOOD, AlertHazard.RAIN_FLOOD -> R.string.alert_hazard_flood
            AlertHazard.OTHER -> R.string.alert_hazard_other
        },
    )

    fun status(item: PlaceAlert): String = if (item.isInForce) {
        resources.getString(R.string.alert_status_in_force)
    } else {
        resources.getString(R.string.alert_status_starts, moment(item.alert.onsetEpochSeconds))
    }

    /** "Today 10:00 – 21:00", "Today 22:00 – tomorrow 09:00" or "From today 10:00". */
    fun interval(alert: WeatherAlert): String {
        val start = moment(alert.onsetEpochSeconds)
        val end = alert.expiresEpochSeconds
            ?: return resources.getString(R.string.alert_interval_open, start)
        val sameDay = localDate(alert.onsetEpochSeconds) == localDate(end)
        return resources.getString(
            R.string.alert_interval,
            capitalized(start),
            if (sameDay) time(end) else moment(end),
        )
    }

    /** "today 10:00", "tomorrow 09:00", "Wed 10:00" or "3 Jan 10:00", for use inside a sentence. */
    fun moment(epochSeconds: Long): String {
        val time = time(epochSeconds)
        return when (alertDay(epochSeconds, nowEpochSeconds, zone)) {
            AlertDay.TODAY -> resources.getString(R.string.alert_moment_today, time)
            AlertDay.TOMORROW -> resources.getString(R.string.alert_moment_tomorrow, time)
            AlertDay.THIS_WEEK -> format(epochSeconds, "EEE HH:mm")
            AlertDay.OTHER -> format(epochSeconds, "d MMM HH:mm")
        }
    }

    /** Only the time while it is still today, otherwise the day as well. */
    fun timeOrMoment(epochSeconds: Long): String =
        if (alertDay(epochSeconds, nowEpochSeconds, zone) == AlertDay.TODAY) time(epochSeconds) else moment(epochSeconds)

    fun momentAsTitle(epochSeconds: Long): String = capitalized(moment(epochSeconds))

    /** Name of a language written in the app language, e.g. "Romanian". */
    fun languageName(languageTag: String): String =
        Locale.forLanguageTag(languageTag).getDisplayLanguage(locale)

    fun time(epochSeconds: Long): String = format(epochSeconds, "HH:mm")

    private fun localDate(epochSeconds: Long) = Instant.ofEpochSecond(epochSeconds).atZone(zone).toLocalDate()

    private fun format(epochSeconds: Long, pattern: String): String =
        DateTimeFormatter.ofPattern(pattern, locale).format(Instant.ofEpochSecond(epochSeconds).atZone(zone))

    private fun capitalized(text: String): String = text.replaceFirstChar { it.titlecase(locale) }
}

@Composable
fun rememberAlertFormatter(zone: ZoneId, nowEpochSeconds: Long): AlertFormatter {
    val resources = LocalResources.current
    val locale = LocalConfiguration.current.locales[0] ?: Locale.ENGLISH
    return remember(resources, locale, zone, nowEpochSeconds) {
        AlertFormatter(resources, locale, zone, nowEpochSeconds)
    }
}
