package io.github.chiciota.cirrus.domain.model

import kotlin.math.roundToInt

enum class LunarPhase {
    NEW_MOON,
    WAXING_CRESCENT,
    FIRST_QUARTER,
    WAXING_GIBBOUS,
    FULL_MOON,
    WANING_GIBBOUS,
    LAST_QUARTER,
    WANING_CRESCENT,
    ;

    companion object {
        private const val SECTOR_DEGREES = 45.0

        /** @param angleDegrees 0 = new moon, 90 = first quarter, 180 = full, 270 = last quarter. */
        fun fromAngle(angleDegrees: Double): LunarPhase =
            entries[(angleDegrees.mod(360.0) / SECTOR_DEGREES).roundToInt() % entries.size]
    }
}

data class MoonInfo(
    val illuminatedFraction: Double,
    /** See [LunarPhase.fromAngle]. */
    val phaseAngleDegrees: Double,
    val nextRiseEpochSeconds: Long?,
    val nextSetEpochSeconds: Long?,
    val nextFullMoonEpochSeconds: Long,
    val nextNewMoonEpochSeconds: Long,
) {
    val phase: LunarPhase get() = LunarPhase.fromAngle(phaseAngleDegrees)
}

sealed interface SunDay {
    data class Regular(
        val sunriseEpochSeconds: Long,
        val sunsetEpochSeconds: Long,
    ) : SunDay {
        val daylightMinutes: Double get() = (sunsetEpochSeconds - sunriseEpochSeconds) / 60.0
    }

    data object PolarDay : SunDay

    data object PolarNight : SunDay
}

enum class PressureTendency {
    RISING,
    STEADY,
    FALLING,
}
