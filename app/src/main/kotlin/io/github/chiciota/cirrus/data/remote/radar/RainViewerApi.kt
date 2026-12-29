package io.github.chiciota.cirrus.data.remote.radar

import kotlinx.serialization.Serializable
import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Url

/** Radar composites of the last two hours (no key, personal and educational use, 100 requests/min). */
interface RainViewerApi {
    @GET("public/weather-maps.json")
    suspend fun getMaps(): RainViewerMapsDto

    @GET
    suspend fun getTile(@Url url: String): ResponseBody

    companion object {
        const val BASE_URL = "https://api.rainviewer.com/"
    }
}

/** [host] and [radar] have no default on purpose: without them there is no radar to show. */
@Serializable
data class RainViewerMapsDto(
    val host: String,
    val radar: RainViewerRadarDto,
)

@Serializable
data class RainViewerRadarDto(
    val past: List<RainViewerFrameDto>,
)

@Serializable
data class RainViewerFrameDto(
    val time: Long,
    val path: String,
)
