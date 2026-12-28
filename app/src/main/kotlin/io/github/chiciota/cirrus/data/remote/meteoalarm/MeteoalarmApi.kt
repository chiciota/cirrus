package io.github.chiciota.cirrus.data.remote.meteoalarm

import kotlinx.serialization.Serializable
import retrofit2.http.GET

/** National warnings published by EUMETNET members through MeteoAlarm (CC BY 4.0, no key). */
interface MeteoalarmApi {
    @GET("api/v1/warnings/feeds-romania")
    suspend fun getRomaniaWarnings(): MeteoalarmFeedDto

    companion object {
        const val BASE_URL = "https://feeds.meteoalarm.org/"
    }
}

/**
 * [warnings] has no default on purpose: a reply without that list is an error, and must never be
 * read as "there are no warnings".
 */
@Serializable
data class MeteoalarmFeedDto(
    val warnings: List<MeteoalarmWarningDto>,
)

@Serializable
data class MeteoalarmWarningDto(
    val alert: CapAlertDto,
    val uuid: String? = null,
)

/** Common Alerting Protocol 1.2 message, limited to the fields the app uses. */
@Serializable
data class CapAlertDto(
    val identifier: String,
    val sent: String? = null,
    val status: String? = null,
    val msgType: String? = null,
    val references: String? = null,
    val info: List<CapInfoDto> = emptyList(),
)

/** One language version of the message. */
@Serializable
data class CapInfoDto(
    val language: String? = null,
    val event: String? = null,
    val headline: String? = null,
    val description: String? = null,
    val instruction: String? = null,
    val severity: String? = null,
    val responseType: List<String> = emptyList(),
    val effective: String? = null,
    val onset: String? = null,
    val expires: String? = null,
    val senderName: String? = null,
    val parameter: List<CapValueDto> = emptyList(),
    val area: List<CapAreaDto> = emptyList(),
)

@Serializable
data class CapAreaDto(
    val areaDesc: String? = null,
    val geocode: List<CapValueDto> = emptyList(),
)

@Serializable
data class CapValueDto(
    val valueName: String? = null,
    val value: String? = null,
)
