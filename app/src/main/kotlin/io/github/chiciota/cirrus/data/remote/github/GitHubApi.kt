package io.github.chiciota.cirrus.data.remote.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET

/** Only the public release list. The app never downloads or installs a new version by itself. */
interface GitHubApi {
    /** The newest finished release. GitHub answers 404 while there is none. */
    @GET("repos/chiciota/cirrus/releases/latest")
    suspend fun getLatestRelease(): GitHubReleaseDto

    companion object {
        const val BASE_URL = "https://api.github.com/"
    }
}

@Serializable
data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String,
)
