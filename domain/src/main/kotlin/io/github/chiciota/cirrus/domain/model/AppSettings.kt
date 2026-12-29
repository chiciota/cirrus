package io.github.chiciota.cirrus.domain.model

enum class AppLanguage(val tag: String) {
    ENGLISH("en"),
    ROMANIAN("ro"),
    ;

    companion object {
        fun fromTag(tag: String?): AppLanguage =
            entries.firstOrNull { it.tag.equals(tag, ignoreCase = true) } ?: ENGLISH
    }
}

enum class ThemePreference {
    SYSTEM,
    LIGHT,
    DARK,
}

enum class WindSpeedUnit {
    KMH,
    MS,
    MPH,
}

enum class PressureUnit {
    HPA,
    MMHG,
}

data class AppSettings(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val theme: ThemePreference = ThemePreference.SYSTEM,
    val temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val windSpeedUnit: WindSpeedUnit = WindSpeedUnit.KMH,
    val pressureUnit: PressureUnit = PressureUnit.HPA,
    val weatherModel: WeatherModel = WeatherModel.AUTO,
    val background: BackgroundSettings = BackgroundSettings(),
    val isUpdateCheckOn: Boolean = true,
)
