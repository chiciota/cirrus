package io.github.chiciota.cirrus.domain

import io.github.chiciota.cirrus.domain.model.DailyWeather
import io.github.chiciota.cirrus.domain.model.MoonInfo
import io.github.chiciota.cirrus.domain.model.SunDay
import java.time.Instant
import org.shredzone.commons.suncalc.MoonIllumination
import org.shredzone.commons.suncalc.MoonPhase
import org.shredzone.commons.suncalc.MoonPosition
import org.shredzone.commons.suncalc.MoonTimes
import org.shredzone.commons.suncalc.SunPosition

/** Offline sun and moon geometry. Sunrise and sunset themselves always come from the forecast API. */
object AstronomyCalculator {

    private const val FULL_DAY_SECONDS = 86_400L

    fun moonInfo(
        latitude: Double,
        longitude: Double,
        epochSeconds: Long,
    ): MoonInfo {
        val instant = Instant.ofEpochSecond(epochSeconds)
        val illumination = MoonIllumination.compute().on(instant).execute()
        val times = MoonTimes.compute().at(latitude, longitude).on(instant).execute()
        return MoonInfo(
            illuminatedFraction = illumination.fraction,
            phaseAngleDegrees = normalizedAngle(illumination.phase),
            nextRiseEpochSeconds = times.rise?.toEpochSecond(),
            nextSetEpochSeconds = times.set?.toEpochSecond(),
            nextFullMoonEpochSeconds = nextPhase(MoonPhase.Phase.FULL_MOON, instant),
            nextNewMoonEpochSeconds = nextPhase(MoonPhase.Phase.NEW_MOON, instant),
        )
    }

    fun moonIlluminatedFraction(epochSeconds: Long): Double =
        MoonIllumination.compute().on(Instant.ofEpochSecond(epochSeconds)).execute().fraction

    fun moonPhaseAngleDegrees(epochSeconds: Long): Double = normalizedAngle(
        MoonIllumination.compute().on(Instant.ofEpochSecond(epochSeconds)).execute().phase,
    )

    /** suncalc counts from -180 (new moon) over 0 (full moon) to 180. */
    private fun normalizedAngle(phase: Double): Double = (phase + 180.0).mod(360.0)

    /** Geometric altitude: refraction is left out because it would add a step at the horizon. */
    fun moonAltitudeDegrees(latitude: Double, longitude: Double, epochSeconds: Long): Double =
        MoonPosition.compute()
            .at(latitude, longitude)
            .on(Instant.ofEpochSecond(epochSeconds))
            .execute()
            .trueAltitude

    fun sunAltitudeDegrees(latitude: Double, longitude: Double, epochSeconds: Long): Double =
        SunPosition.compute()
            .at(latitude, longitude)
            .on(Instant.ofEpochSecond(epochSeconds))
            .execute()
            .trueAltitude

    /**
     * Open-Meteo has no explicit polar flag: it reports sunrise == sunset (both midnight) during
     * polar night, and a sunset one full day after sunrise during polar day.
     */
    fun sunDay(day: DailyWeather): SunDay? {
        val sunrise = day.sunriseEpochSeconds ?: return null
        val sunset = day.sunsetEpochSeconds ?: return null
        val daylight = sunset - sunrise
        return when {
            daylight <= 0L -> SunDay.PolarNight
            daylight >= FULL_DAY_SECONDS -> SunDay.PolarDay
            else -> SunDay.Regular(sunriseEpochSeconds = sunrise, sunsetEpochSeconds = sunset)
        }
    }

    private fun nextPhase(phase: MoonPhase.Phase, from: Instant): Long =
        MoonPhase.compute().phase(phase).on(from).execute().time.toEpochSecond()
}
