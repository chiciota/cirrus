package io.github.chiciota.cirrus.data.local

import io.github.chiciota.cirrus.domain.model.AlertHazard
import io.github.chiciota.cirrus.domain.model.AlertLevel
import io.github.chiciota.cirrus.domain.model.AlertText
import io.github.chiciota.cirrus.domain.model.WeatherAlert
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Singleton
class AlertPayloadCodec @Inject constructor(
    private val json: Json,
) {
    fun encode(alerts: List<WeatherAlert>): String = json.encodeToString(alerts.map { it.toCached() })

    /** `null` when the stored text cannot be read, so the caller can report it as unavailable. */
    fun decode(payloadJson: String): List<WeatherAlert>? = try {
        json.decodeFromString<List<CachedAlert>>(payloadJson).map { it.toDomain() }
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
}

@Serializable
private data class CachedAlert(
    val id: String,
    val level: Int,
    val hazard: Int,
    val counties: List<String>,
    val onset: Long,
    val expires: Long? = null,
    val sent: Long,
    val sender: String? = null,
    val texts: List<CachedAlertText> = emptyList(),
)

@Serializable
private data class CachedAlertText(
    val language: String? = null,
    val headline: String? = null,
    val description: String? = null,
    val instruction: String? = null,
)

private fun WeatherAlert.toCached() = CachedAlert(
    id = id,
    level = level.code,
    hazard = hazard.code,
    counties = countyCodes.sorted(),
    onset = onsetEpochSeconds,
    expires = expiresEpochSeconds,
    sent = sentEpochSeconds,
    sender = senderName,
    texts = texts.map { CachedAlertText(it.languageTag, it.headline, it.description, it.instruction) },
)

private fun CachedAlert.toDomain() = WeatherAlert(
    id = id,
    level = requireNotNull(AlertLevel.fromCode(level)) { "Unknown alert level $level" },
    hazard = AlertHazard.fromCode(hazard),
    countyCodes = counties.toSet(),
    onsetEpochSeconds = onset,
    expiresEpochSeconds = expires,
    sentEpochSeconds = sent,
    senderName = sender,
    texts = texts.map { AlertText(it.language, it.headline, it.description, it.instruction) },
)
