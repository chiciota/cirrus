package io.github.chiciota.cirrus.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.chiciota.cirrus.BuildConfig
import io.github.chiciota.cirrus.data.remote.github.GitHubApi
import io.github.chiciota.cirrus.data.remote.meteoalarm.MeteoalarmApi
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoAirQualityApi
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoForecastApi
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoGeocodingApi
import io.github.chiciota.cirrus.data.remote.openmeteo.OpenMeteoParams
import io.github.chiciota.cirrus.data.remote.radar.RainViewerApi
import io.github.chiciota.cirrus.data.repository.AlertDiagnostics
import io.github.chiciota.cirrus.data.repository.LogcatAlertDiagnostics
import java.time.Clock
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/** The version name of this build. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class InstalledVersion

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideClock(): Clock = Clock.systemUTC()

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("User-Agent", "Cirrus/${BuildConfig.VERSION_NAME} (Android)")
                .build()
            chain.proceed(request)
        }
        .build()

    @Provides
    @Singleton
    fun provideOpenMeteoForecastApi(
        okHttpClient: OkHttpClient,
        json: Json,
    ): OpenMeteoForecastApi = buildRetrofit(
        baseUrl = OpenMeteoParams.FORECAST_BASE_URL,
        okHttpClient = okHttpClient,
        json = json,
    ).create(OpenMeteoForecastApi::class.java)

    @Provides
    @Singleton
    fun provideOpenMeteoAirQualityApi(
        okHttpClient: OkHttpClient,
        json: Json,
    ): OpenMeteoAirQualityApi = buildRetrofit(
        baseUrl = OpenMeteoParams.AIR_QUALITY_BASE_URL,
        okHttpClient = okHttpClient,
        json = json,
    ).create(OpenMeteoAirQualityApi::class.java)

    @Provides
    @Singleton
    fun provideOpenMeteoGeocodingApi(
        okHttpClient: OkHttpClient,
        json: Json,
    ): OpenMeteoGeocodingApi = buildRetrofit(
        baseUrl = OpenMeteoParams.GEOCODING_BASE_URL,
        okHttpClient = okHttpClient,
        json = json,
    ).create(OpenMeteoGeocodingApi::class.java)

    @Provides
    @Singleton
    fun provideMeteoalarmApi(
        okHttpClient: OkHttpClient,
        json: Json,
    ): MeteoalarmApi = buildRetrofit(
        baseUrl = MeteoalarmApi.BASE_URL,
        okHttpClient = okHttpClient,
        json = json,
    ).create(MeteoalarmApi::class.java)

    @Provides
    @Singleton
    fun provideRainViewerApi(
        okHttpClient: OkHttpClient,
        json: Json,
    ): RainViewerApi = buildRetrofit(
        baseUrl = RainViewerApi.BASE_URL,
        okHttpClient = okHttpClient,
        json = json,
    ).create(RainViewerApi::class.java)

    @Provides
    @Singleton
    fun provideGitHubApi(
        okHttpClient: OkHttpClient,
        json: Json,
    ): GitHubApi = buildRetrofit(
        baseUrl = GitHubApi.BASE_URL,
        okHttpClient = okHttpClient,
        json = json,
    ).create(GitHubApi::class.java)

    @Provides
    @InstalledVersion
    fun provideInstalledVersion(): String = BuildConfig.VERSION_NAME

    @Provides
    fun provideAlertDiagnostics(logcat: LogcatAlertDiagnostics): AlertDiagnostics = logcat

    private fun buildRetrofit(
        baseUrl: String,
        okHttpClient: OkHttpClient,
        json: Json,
    ): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
}
