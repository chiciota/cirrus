package io.github.chiciota.cirrus.data.remote.openmeteo

import io.github.chiciota.cirrus.domain.CoordinateRounding
import io.github.chiciota.cirrus.domain.model.WeatherModel
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class OpenMeteoRetrofitWiringTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    @Test
    fun forecastApiSendsRequiredQueryParamsAndDeserializesFixtures() = runTest {
        val recordedUrls = mutableListOf<HttpUrl>()
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request()
                recordedUrls += request.url
                val body = when (request.url.queryParameter("models")) {
                    "ecmwf_ifs" -> loadFixture("forecast_bucharest_ecmwf.json")
                    "icon_seamless" -> loadFixture("forecast_bucharest_icon.json")
                    else -> loadFixture("forecast_bucharest_auto.json")
                }
                Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val api = Retrofit.Builder()
            .baseUrl(OpenMeteoParams.FORECAST_BASE_URL)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(OpenMeteoForecastApi::class.java)

        val (lat, lon) = CoordinateRounding.roundPair(44.43225, 26.10626)

        val autoResp = api.getForecast(lat, lon, models = WeatherModel.AUTO.toOpenMeteoModelParam())
        val ecmwfResp = api.getForecast(lat, lon, models = WeatherModel.ECMWF.toOpenMeteoModelParam())
        val iconResp = api.getForecast(lat, lon, models = WeatherModel.ICON.toOpenMeteoModelParam())

        assertEquals(3, recordedUrls.size)

        val autoUrl = recordedUrls[0]
        assertEquals("44.43", autoUrl.queryParameter("latitude"))
        assertEquals("26.11", autoUrl.queryParameter("longitude"))
        assertEquals("1", autoUrl.queryParameter("past_days"))
        assertEquals("10", autoUrl.queryParameter("forecast_days"))
        assertEquals("auto", autoUrl.queryParameter("timezone"))
        assertNull(autoUrl.queryParameter("models"))

        assertEquals("ecmwf_ifs", recordedUrls[1].queryParameter("models"))
        assertEquals("icon_seamless", recordedUrls[2].queryParameter("models"))

        assertEquals("Europe/Bucharest", autoResp.timezone)
        assertEquals("Europe/Bucharest", ecmwfResp.timezone)
        assertEquals("Europe/Bucharest", iconResp.timezone)
    }

    private fun loadFixture(fileName: String): String = requireNotNull(
        javaClass.classLoader?.getResourceAsStream("fixtures/$fileName"),
    ) { "Missing fixture $fileName" }.bufferedReader().use { it.readText() }
}
