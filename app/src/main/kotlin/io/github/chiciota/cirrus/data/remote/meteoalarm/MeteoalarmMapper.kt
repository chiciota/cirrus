package io.github.chiciota.cirrus.data.remote.meteoalarm

import io.github.chiciota.cirrus.domain.model.AlertHazard
import io.github.chiciota.cirrus.domain.model.AlertLevel
import io.github.chiciota.cirrus.domain.model.AlertText
import io.github.chiciota.cirrus.domain.model.WeatherAlert
import java.time.DateTimeException
import java.time.OffsetDateTime

data class MappedAlerts(
    val alerts: List<WeatherAlert>,
    /** Area codes that match no known county. They are ignored, never guessed. */
    val unknownAreaCodes: Set<String>,
    /** Real warnings that could not be read, so the feed must not be treated as complete. */
    val unreadableIds: List<String>,
)

/** Turns CAP messages into warnings for known counties. */
object MeteoalarmMapper {

    private const val STATUS_ACTUAL = "Actual"
    private const val RESPONSE_ALL_CLEAR = "AllClear"
    private const val GREEN_LEVEL = 1
    private val WARNING_TYPES = setOf("Alert", "Update")
    private val REPLACING_TYPES = setOf("Update", "Cancel")
    private val LevelInEvent = Regex("""awareness_level\s*=\s*(\d+)""")
    private val TypeInEvent = Regex("""awareness_type\s*=\s*(\d+)""")
    private val LeadingNumber = Regex("""^\s*(\d+)""")

    fun map(feed: MeteoalarmFeedDto, knownCountyCodes: Set<String>): MappedAlerts {
        val messages = feed.warnings.map { it.alert }.filter { it.status == STATUS_ACTUAL }
        val replaced = replacedIds(messages)
        val unknownCodes = sortedSetOf<String>()
        val unreadable = mutableListOf<String>()

        val alerts = messages
            .filter { it.msgType in WARNING_TYPES && it.identifier !in replaced }
            .flatMap { message ->
                val infos = message.info.filterNot { RESPONSE_ALL_CLEAR in it.responseType || it.isGreen() }
                // Language versions of one warning share everything except the text.
                val groups = infos.groupBy { it.key(message) }
                groups.entries.mapIndexedNotNull { index, (key, versions) ->
                    unknownCodes += key.areaCodes - knownCountyCodes
                    val counties = key.areaCodes intersect knownCountyCodes
                    if (counties.isEmpty()) return@mapIndexedNotNull null
                    if (key.level == null || key.onset == null || key.sent == null) {
                        unreadable += message.identifier
                        return@mapIndexedNotNull null
                    }
                    WeatherAlert(
                        id = if (groups.size == 1) message.identifier else "${message.identifier}#$index",
                        level = key.level,
                        hazard = key.hazard,
                        countyCodes = counties,
                        onsetEpochSeconds = key.onset,
                        expiresEpochSeconds = key.expires,
                        sentEpochSeconds = key.sent,
                        senderName = versions.firstNotNullOfOrNull { it.senderName?.trimToNull() },
                        texts = versions.map { it.toText() },
                    )
                }
            }
        return MappedAlerts(alerts, unknownCodes, unreadable.distinct())
    }

    /** Identifiers withdrawn by a later update or cancellation ("sender,identifier,sent" triples). */
    internal fun replacedIds(messages: List<CapAlertDto>): Set<String> = messages
        .filter { it.msgType in REPLACING_TYPES }
        .flatMap { it.references.orEmpty().split(Regex("\\s+")) }
        .mapNotNull { it.split(',').getOrNull(1)?.trimToNull() }
        .toSet()

    private data class WarningKey(
        val level: AlertLevel?,
        val hazard: AlertHazard,
        val areaCodes: Set<String>,
        val onset: Long?,
        val expires: Long?,
        val sent: Long?,
    )

    private fun CapInfoDto.key(message: CapAlertDto): WarningKey {
        val sent = message.sent.toEpochSecondsOrNull()
        return WarningKey(
            level = AlertLevel.fromCode(levelCode()),
            hazard = AlertHazard.fromCode(
                leadingNumber("awareness_type") ?: event?.let(TypeInEvent::find)?.number(),
            ),
            areaCodes = area.flatMap { it.geocode }.mapNotNull { it.value?.trimToNull() }.toSet(),
            onset = onset.toEpochSecondsOrNull() ?: effective.toEpochSecondsOrNull() ?: sent,
            expires = expires.toEpochSecondsOrNull(),
            sent = sent,
        )
    }

    private fun CapInfoDto.isGreen(): Boolean = levelCode() == GREEN_LEVEL

    /**
     * The "awareness_level" parameter ("2; yellow; Moderate"), else the same number inside the
     * event text used by the Romanian service, else the CAP severity it stands for.
     */
    private fun CapInfoDto.levelCode(): Int? =
        leadingNumber("awareness_level")
            ?: event?.let(LevelInEvent::find)?.number()
            ?: when (severity) {
                "Minor" -> GREEN_LEVEL
                "Moderate" -> AlertLevel.YELLOW.code
                "Severe" -> AlertLevel.ORANGE.code
                "Extreme" -> AlertLevel.RED.code
                else -> null
            }

    private fun CapInfoDto.leadingNumber(parameterName: String): Int? = parameter
        .firstOrNull { it.valueName == parameterName }
        ?.value
        ?.let(LeadingNumber::find)
        ?.number()

    private fun MatchResult.number(): Int? = groupValues[1].toIntOrNull()

    private fun CapInfoDto.toText() = AlertText(
        languageTag = language?.trimToNull(),
        // Some services put "awareness_type=5, awareness_level=2" here, which says nothing to people.
        headline = headline?.trimToNull()?.takeUnless { "awareness_" in it },
        description = description?.trimToNull(),
        instruction = instruction?.trimToNull(),
    )

    private fun String?.toEpochSecondsOrNull(): Long? = this?.let {
        try {
            OffsetDateTime.parse(it.trim()).toEpochSecond()
        } catch (_: DateTimeException) {
            null
        }
    }

    private fun String.trimToNull(): String? = trim().ifEmpty { null }
}
