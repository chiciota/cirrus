package io.github.chiciota.cirrus.data.location

import io.github.chiciota.cirrus.domain.CountyLocator
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

data class LocationFix(
    val latitude: Double,
    val longitude: Double,
    val timeEpochMillis: Long,
)

data class ReverseGeocodeResult(
    val cityName: String?,
    val countryCode: String?,
)

interface LocationBackend {
    fun hasCoarseLocationPermission(): Boolean
    fun isLocationEnabled(): Boolean
    fun bestProvider(): String?
    suspend fun requestCurrentLocation(provider: String): LocationFix?
    fun getLastKnownLocation(): LocationFix?
}

interface ReverseGeocoderBackend {
    fun isPresent(): Boolean
    suspend fun lookup(latitude: Double, longitude: Double): ReverseGeocodeResult?
}

sealed interface LocationLookupResult {
    data object PermissionDenied : LocationLookupResult
    data object LocationDisabled : LocationLookupResult
    data object Unavailable : LocationLookupResult

    data class Resolved(
        val latitude: Double,
        val longitude: Double,
        /** Null when neither Android Geocoder nor offline CountyLocator returned a name; UI uses "Current location". */
        val resolvedName: String?,
        val countryCode: String?,
        val countyCode: String?,
    ) : LocationLookupResult
}

/**
 * Resolves the device's coarse location without blocking the UI:
 * 1. Requests current location (FUSED_PROVIDER on Android 12+ if present, else NETWORK_PROVIDER)
 *    with a strict total 8-second timeout.
 * 2. Falls back to `getLastKnownLocation` if younger than 2 hours.
 * 3. Resolves city name via Android's built-in `Geocoder` (5-second timeout), falling back to
 *    offline [CountyLocator] county name, then null (localized "Current location").
 */
@Singleton
class CurrentLocationResolver @Inject constructor(
    private val locationBackend: LocationBackend,
    private val geocoderBackend: ReverseGeocoderBackend,
    private val countyLocator: CountyLocator,
    private val clock: Clock,
) {

    suspend fun resolve(): LocationLookupResult {
        if (!locationBackend.hasCoarseLocationPermission()) {
            return LocationLookupResult.PermissionDenied
        }
        if (!locationBackend.isLocationEnabled()) {
            return LocationLookupResult.LocationDisabled
        }

        val provider = locationBackend.bestProvider()
        val liveFix = if (provider != null) {
            try {
                withTimeoutOrNull(CURRENT_LOCATION_TIMEOUT_MS) {
                    locationBackend.requestCurrentLocation(provider)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                null
            }
        } else {
            null
        }

        val fix = liveFix ?: freshLastKnownLocation()
            ?: return LocationLookupResult.Unavailable

        val geocode = if (geocoderBackend.isPresent()) {
            try {
                withTimeoutOrNull(GEOCODER_TIMEOUT_MS) {
                    geocoderBackend.lookup(fix.latitude, fix.longitude)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                null
            }
        } else {
            null
        }

        val county = countyLocator.findCounty(
            latitude = fix.latitude,
            longitude = fix.longitude,
            countryCode = geocode?.countryCode,
        )

        val resolvedName = geocode?.cityName?.takeIf { it.isNotBlank() }
            ?: county?.name

        val resolvedCountry = geocode?.countryCode?.takeIf { it.isNotBlank() }
            ?: if (county != null) "RO" else null

        return LocationLookupResult.Resolved(
            latitude = fix.latitude,
            longitude = fix.longitude,
            resolvedName = resolvedName,
            countryCode = resolvedCountry,
            countyCode = county?.nuts3Code,
        )
    }

    private fun freshLastKnownLocation(): LocationFix? {
        val candidate = try {
            locationBackend.getLastKnownLocation()
        } catch (_: Throwable) {
            null
        } ?: return null

        val ageMillis = clock.millis() - candidate.timeEpochMillis
        return if (ageMillis in 0L..LAST_KNOWN_MAX_AGE_MS) candidate else null
    }

    companion object {
        const val CURRENT_LOCATION_TIMEOUT_MS: Long = 8_000L
        const val LAST_KNOWN_MAX_AGE_MS: Long = 2L * 60L * 60L * 1_000L
        const val GEOCODER_TIMEOUT_MS: Long = 5_000L
    }
}
