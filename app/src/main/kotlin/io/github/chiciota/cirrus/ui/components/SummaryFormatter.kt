package io.github.chiciota.cirrus.ui.components

import android.content.Context
import androidx.annotation.StringRes
import io.github.chiciota.cirrus.R
import io.github.chiciota.cirrus.domain.model.ComparisonReference
import io.github.chiciota.cirrus.domain.model.PrecipitationTiming
import io.github.chiciota.cirrus.domain.model.SummaryEvent
import io.github.chiciota.cirrus.domain.model.TemperatureComparison
import io.github.chiciota.cirrus.domain.model.TemperatureUnit
import io.github.chiciota.cirrus.domain.model.WeatherSummary
import java.util.Locale
import kotlin.math.roundToInt

fun interface StringResolver {
    fun getString(@StringRes resId: Int, vararg formatArgs: Any): String
}

object SummaryFormatter {

    fun format(
        context: Context,
        summary: WeatherSummary,
        temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
        locale: Locale = context.resources.configuration.locales[0] ?: Locale.ENGLISH,
    ): String = format(
        strings = StringResolver { resId, args ->
            if (args.isEmpty()) context.getString(resId) else context.getString(resId, *args)
        },
        summary = summary,
        temperatureUnit = temperatureUnit,
        locale = locale,
    )

    fun format(
        strings: StringResolver,
        summary: WeatherSummary,
        temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
        locale: Locale = Locale.ENGLISH,
    ): String {
        val comparisonText = formatComparison(strings, summary.comparison, temperatureUnit)
        val eventText = formatEvent(strings, summary.event)

        return if (comparisonText == null) {
            eventText.replaceFirstChar { ch ->
                if (ch.isLowerCase()) ch.titlecase(locale) else ch.toString()
            }
        } else {
            strings.getString(R.string.summary_joiner, comparisonText, eventText)
        }
    }

    private fun formatComparison(
        strings: StringResolver,
        comparison: TemperatureComparison,
        unit: TemperatureUnit,
    ): String? {
        val unitSymbol = when (unit) {
            TemperatureUnit.CELSIUS -> strings.getString(R.string.unit_celsius)
            TemperatureUnit.FAHRENHEIT -> strings.getString(R.string.unit_fahrenheit)
        }

        return when (comparison) {
            is TemperatureComparison.Warmer -> {
                val delta = convertDelta(comparison.deltaCelsius, unit)
                val resId = when (comparison.reference) {
                    ComparisonReference.TODAY_VS_YESTERDAY -> R.string.summary_warmer_yesterday
                    ComparisonReference.TOMORROW_VS_TODAY -> R.string.summary_warmer_tomorrow
                }
                strings.getString(resId, delta, unitSymbol)
            }

            is TemperatureComparison.Colder -> {
                val delta = convertDelta(comparison.deltaCelsius, unit)
                val resId = when (comparison.reference) {
                    ComparisonReference.TODAY_VS_YESTERDAY -> R.string.summary_colder_yesterday
                    ComparisonReference.TOMORROW_VS_TODAY -> R.string.summary_colder_tomorrow
                }
                strings.getString(resId, delta, unitSymbol)
            }

            is TemperatureComparison.Similar -> {
                val resId = when (comparison.reference) {
                    ComparisonReference.TODAY_VS_YESTERDAY -> R.string.summary_similar_yesterday
                    ComparisonReference.TOMORROW_VS_TODAY -> R.string.summary_similar_tomorrow
                }
                strings.getString(resId)
            }

            TemperatureComparison.Unavailable -> null
        }
    }

    private fun formatEvent(
        strings: StringResolver,
        event: SummaryEvent,
    ): String = when (event) {
        is SummaryEvent.Thunderstorm -> formatTimedEvent(
            strings = strings,
            hourOfDay = event.hourOfDay,
            afterRes = R.string.summary_event_thunderstorm_after,
            nowRes = R.string.summary_event_thunderstorm_now,
        )

        is SummaryEvent.FreezingRain -> formatTimedEvent(
            strings = strings,
            hourOfDay = event.hourOfDay,
            afterRes = R.string.summary_event_freezing_rain_after,
            nowRes = R.string.summary_event_freezing_rain_now,
        )

        is SummaryEvent.Snow -> formatPrecipitationEvent(
            strings = strings,
            timing = event.timing,
            afterRes = R.string.summary_event_snow_after,
            stopsRes = R.string.summary_event_snow_stops,
            continuesRes = R.string.summary_event_snow_continues,
        )

        is SummaryEvent.Rain -> formatPrecipitationEvent(
            strings = strings,
            timing = event.timing,
            afterRes = R.string.summary_event_rain_after,
            stopsRes = R.string.summary_event_rain_stops,
            continuesRes = R.string.summary_event_rain_continues,
        )

        is SummaryEvent.StrongWind -> formatTimedEvent(
            strings = strings,
            hourOfDay = event.hourOfDay,
            afterRes = R.string.summary_event_wind_after,
            nowRes = R.string.summary_event_wind_now,
        )

        is SummaryEvent.Fog -> formatTimedEvent(
            strings = strings,
            hourOfDay = event.hourOfDay,
            afterRes = R.string.summary_event_fog_after,
            nowRes = R.string.summary_event_fog_now,
        )

        is SummaryEvent.Frost -> formatTimedEvent(
            strings = strings,
            hourOfDay = event.hourOfDay,
            afterRes = R.string.summary_event_frost_after,
            nowRes = R.string.summary_event_frost_now,
        )

        is SummaryEvent.HighUv -> formatTimedEvent(
            strings = strings,
            hourOfDay = event.hourOfDay,
            afterRes = R.string.summary_event_high_uv_after,
            nowRes = R.string.summary_event_high_uv_now,
        )

        SummaryEvent.None -> strings.getString(R.string.summary_event_none)
    }

    private fun formatTimedEvent(
        strings: StringResolver,
        hourOfDay: Int?,
        @StringRes afterRes: Int,
        @StringRes nowRes: Int,
    ): String = if (hourOfDay == null) {
        strings.getString(nowRes)
    } else {
        strings.getString(afterRes, formatHour(strings, hourOfDay))
    }

    private fun formatPrecipitationEvent(
        strings: StringResolver,
        timing: PrecipitationTiming,
        @StringRes afterRes: Int,
        @StringRes stopsRes: Int,
        @StringRes continuesRes: Int,
    ): String = when (timing) {
        is PrecipitationTiming.StartsAfter ->
            strings.getString(afterRes, formatHour(strings, timing.hourOfDay))

        is PrecipitationTiming.StopsAt ->
            strings.getString(stopsRes, formatHour(strings, timing.hourOfDay))

        PrecipitationTiming.Continues ->
            strings.getString(continuesRes)
    }

    private fun formatHour(strings: StringResolver, hourOfDay: Int): String =
        strings.getString(R.string.summary_hour_format, hourOfDay)

    private fun convertDelta(deltaCelsius: Double, unit: TemperatureUnit): Int = when (unit) {
        TemperatureUnit.CELSIUS -> deltaCelsius.roundToInt()
        TemperatureUnit.FAHRENHEIT -> (deltaCelsius * 9.0 / 5.0).roundToInt()
    }
}
