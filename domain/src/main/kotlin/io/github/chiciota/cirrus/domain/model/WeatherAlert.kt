package io.github.chiciota.cirrus.domain.model

/** Meteoalarm awareness levels that are real warnings. Level 1 (green) means "nothing expected". */
enum class AlertLevel(val code: Int) {
    YELLOW(2),
    ORANGE(3),
    RED(4),
    ;

    companion object {
        fun fromCode(code: Int?): AlertLevel? = entries.firstOrNull { it.code == code }
    }
}

/** Meteoalarm awareness types. [OTHER] covers a type the app does not know yet. */
enum class AlertHazard(val code: Int) {
    WIND(1),
    SNOW_ICE(2),
    THUNDERSTORM(3),
    FOG(4),
    HIGH_TEMPERATURE(5),
    LOW_TEMPERATURE(6),
    COASTAL_EVENT(7),
    FOREST_FIRE(8),
    AVALANCHE(9),
    RAIN(10),
    FLOOD(12),
    RAIN_FLOOD(13),
    OTHER(0),
    ;

    companion object {
        fun fromCode(code: Int?): AlertHazard = entries.firstOrNull { it.code == code } ?: OTHER
    }
}

/** What the issuing service wrote, in one language. Shown unchanged. */
data class AlertText(
    val languageTag: String?,
    val headline: String?,
    val description: String?,
    val instruction: String?,
)

data class WeatherAlert(
    val id: String,
    val level: AlertLevel,
    val hazard: AlertHazard,
    /** NUTS3 codes of the counties covered. */
    val countyCodes: Set<String>,
    val onsetEpochSeconds: Long,
    /** `null` when the source gives no end. */
    val expiresEpochSeconds: Long?,
    val sentEpochSeconds: Long,
    val senderName: String?,
    val texts: List<AlertText>,
) {
    /**
     * Text in [language] when the source provides it, otherwise in the first language that has any
     * content, so a warning is never hidden just because it was not translated.
     */
    fun textFor(language: String): AlertText? {
        val usable = texts.filter { !it.description.isNullOrBlank() || !it.instruction.isNullOrBlank() }
        return usable.firstOrNull { it.isIn(language) } ?: usable.firstOrNull()
    }
}

fun AlertText.isIn(language: String): Boolean =
    languageTag?.substringBefore('-')?.equals(language, ignoreCase = true) == true

/** A warning that concerns one place and has not ended. */
data class PlaceAlert(
    val alert: WeatherAlert,
    /** `false` while the warning is issued but its interval has not started. */
    val isInForce: Boolean,
)
