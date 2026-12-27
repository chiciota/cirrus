package io.github.chiciota.cirrus.data.remote.openmeteo

import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeParseException

/**
 * Parses Open-Meteo ISO-8601 local timestamps (`timezone=auto`) into exact UTC epoch seconds.
 *
 * Open-Meteo emits local wall-clock strings aligned to the response's `utc_offset_seconds`
 * (matching its `unixtime` output without repeating or skipping hours across DST transitions).
 * Converting with `ZoneOffset.ofTotalSeconds(utcOffsetSeconds)` preserves monotonic hourly UTC
 * instants across both spring-forward and fall-back DST switches, while `resolveZoneId` yields
 * the real IANA [ZoneId] for DST-aware local display.
 */
object OpenMeteoTimeParser {

    fun parseToEpochSeconds(
        isoTime: String?,
        utcOffsetSeconds: Int,
    ): Long? {
        if (isoTime.isNullOrBlank()) return null
        val trimmed = isoTime.trim()
        return try {
            if (hasExplicitOffset(trimmed)) {
                OffsetDateTime.parse(trimmed).toEpochSecond()
            } else {
                val offset = ZoneOffset.ofTotalSeconds(utcOffsetSeconds)
                LocalDateTime.parse(trimmed).toEpochSecond(offset)
            }
        } catch (_: DateTimeParseException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    fun resolveZoneId(
        timezone: String?,
        utcOffsetSeconds: Int,
    ): ZoneId {
        if (!timezone.isNullOrBlank()) {
            try {
                return ZoneId.of(timezone)
            } catch (_: Exception) {
                // Fall back to fixed UTC offset below.
            }
        }
        return ZoneOffset.ofTotalSeconds(utcOffsetSeconds)
    }

    private fun hasExplicitOffset(isoTime: String): Boolean {
        val tIndex = isoTime.indexOf('T')
        if (tIndex < 0) return false
        val timePart = isoTime.substring(tIndex + 1)
        return timePart.endsWith("Z", ignoreCase = true) ||
            timePart.contains('+') ||
            timePart.contains('-')
    }
}
