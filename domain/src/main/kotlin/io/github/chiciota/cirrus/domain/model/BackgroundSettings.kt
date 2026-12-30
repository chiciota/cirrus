package io.github.chiciota.cirrus.domain.model

/** Everything the widget and the notifications need to know when the app is closed. */
data class BackgroundSettings(
    /** A saved city, or `null` for the last known location. */
    val fixedPlaceId: Long? = null,
    val widgetBackground: WidgetBackground = WidgetBackground.CARD,
    val isMorningSummaryOn: Boolean = false,
    /** Local time of the morning summary, as minutes after midnight. */
    val morningMinuteOfDay: Int = DEFAULT_MORNING_MINUTE,
    val areOfficialWarningsOn: Boolean = false,
    val isRainAlertOn: Boolean = false,
    val rainThreshold: RainThreshold = RainThreshold.ANY,
    val isFrostAlertOn: Boolean = false,
    val frostThreshold: FrostThreshold = FrostThreshold.ZERO,
    val isWindAlertOn: Boolean = false,
    val windThreshold: WindThreshold = WindThreshold.STRONG,
) {
    val hasThresholdAlerts: Boolean get() = isRainAlertOn || isFrostAlertOn || isWindAlertOn

    val hasAnyNotification: Boolean
        get() = isMorningSummaryOn || areOfficialWarningsOn || hasThresholdAlerts

    companion object {
        const val DEFAULT_MORNING_MINUTE = 7 * 60
    }
}

/** How the widget sits on the home screen wallpaper. */
enum class WidgetBackground {
    /** Solid sky card following the chosen theme. */
    CARD,

    /** Tinted translucent glass that stays readable over busy wallpapers. */
    TRANSLUCENT,

    /** No card frame; soft shadow behind text and icons for photo wallpapers. */
    TRANSPARENT,
}

enum class RainThreshold(val mmPerHour: Double) {
    ANY(0.2),
    LIGHT(1.0),
    MODERATE(2.5),
    HEAVY(5.0),
}

enum class FrostThreshold(val celsius: Double) {
    NEAR_ZERO(2.0),
    ZERO(0.0),
    HARD(-5.0),
    SEVERE(-10.0),
}

/** Compared with gusts, which do the damage, not with the mean speed. */
enum class WindThreshold(val gustsKmh: Double) {
    BREEZY(40.0),
    STRONG(55.0),
    STORMY(70.0),
    VIOLENT(90.0),
}

enum class ThresholdKind {
    RAIN,
    FROST,
    WIND,
}

/** The most dangerous form of precipitation during a rain event. */
enum class PrecipitationType {
    RAIN,
    SNOW,
    FREEZING_RAIN,
    THUNDERSTORM,
}

/** A stretch of hours that crosses a limit chosen by the user. */
data class ThresholdEvent(
    val kind: ThresholdKind,
    val startEpochSeconds: Long,
    /** End of the last hour that crosses the limit. */
    val endEpochSeconds: Long,
    /** Highest mm/h or gust in km/h, or lowest temperature in °C. */
    val peak: Double,
    val maxProbabilityPercent: Int? = null,
    val precipitationType: PrecipitationType? = null,
) {
    fun isInProgress(nowEpochSeconds: Long): Boolean = startEpochSeconds <= nowEpochSeconds
}
