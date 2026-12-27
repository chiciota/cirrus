package io.github.chiciota.cirrus.data.location

import io.github.chiciota.cirrus.domain.CountyLocator
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CurrentLocationResolverTest {

    private val nowMillis = 1_798_394_400_000L
    private val clock = Clock.fixed(Instant.ofEpochMilli(nowMillis), ZoneOffset.UTC)
    private val countyLocator = CountyLocator.default()

    @Test
    fun returnsPermissionDeniedImmediatelyWhenCoarsePermissionMissing() = runTest {
        val resolver = CurrentLocationResolver(
            locationBackend = FakeLocationBackend(hasPermission = false),
            geocoderBackend = FakeGeocoderBackend(),
            countyLocator = countyLocator,
            clock = clock,
        )

        val result = resolver.resolve()

        assertEquals(LocationLookupResult.PermissionDenied, result)
        assertEquals(0L, currentTime)
    }

    @Test
    fun returnsLocationDisabledImmediatelyWhenDeviceLocationIsOff() = runTest {
        val resolver = CurrentLocationResolver(
            locationBackend = FakeLocationBackend(hasPermission = true, locationEnabled = false),
            geocoderBackend = FakeGeocoderBackend(),
            countyLocator = countyLocator,
            clock = clock,
        )

        val result = resolver.resolve()

        assertEquals(LocationLookupResult.LocationDisabled, result)
        assertEquals(0L, currentTime)
    }

    @Test
    fun timesOutAtEightSecondsAndFallsBackToRecentLastKnownLocation() = runTest {
        val recentFix = LocationFix(
            latitude = 44.4268,
            longitude = 26.1025,
            timeEpochMillis = nowMillis - 45L * 60L * 1_000L, // 45 minutes ago (< 2h)
        )
        val resolver = CurrentLocationResolver(
            locationBackend = FakeLocationBackend(
                currentFixDelayMs = 60_000L, // hangs well past 8s
                lastKnown = recentFix,
            ),
            geocoderBackend = FakeGeocoderBackend(
                present = true,
                result = ReverseGeocodeResult(cityName = "Bucharest", countryCode = "RO"),
            ),
            countyLocator = countyLocator,
            clock = clock,
        )

        val result = resolver.resolve()

        assertEquals(CurrentLocationResolver.CURRENT_LOCATION_TIMEOUT_MS, currentTime)
        val resolved = result as LocationLookupResult.Resolved
        assertEquals("Bucharest", resolved.resolvedName)
        assertEquals("RO", resolved.countryCode)
        assertEquals("RO321", resolved.countyCode)
    }

    @Test
    fun ignoresLastKnownLocationOlderThanTwoHoursAndReturnsUnavailableWithinEightSeconds() = runTest {
        val staleFix = LocationFix(
            latitude = 44.4268,
            longitude = 26.1025,
            timeEpochMillis = nowMillis - CurrentLocationResolver.LAST_KNOWN_MAX_AGE_MS - 60_000L,
        )
        val resolver = CurrentLocationResolver(
            locationBackend = FakeLocationBackend(
                currentFixDelayMs = 30_000L,
                lastKnown = staleFix,
            ),
            geocoderBackend = FakeGeocoderBackend(),
            countyLocator = countyLocator,
            clock = clock,
        )

        val result = resolver.resolve()

        assertEquals(LocationLookupResult.Unavailable, result)
        assertEquals(CurrentLocationResolver.CURRENT_LOCATION_TIMEOUT_MS, currentTime)
    }

    @Test
    fun worksWithoutGeocoderUsingOfflineCountyNameInRomaniaAndNullAbroad() = runTest {
        val romaniaResolver = CurrentLocationResolver(
            locationBackend = FakeLocationBackend(
                currentFix = LocationFix(44.4925, 26.1914, nowMillis), // Voluntari, Ilfov
            ),
            geocoderBackend = FakeGeocoderBackend(present = false),
            countyLocator = countyLocator,
            clock = clock,
        )

        val roResolved = romaniaResolver.resolve() as LocationLookupResult.Resolved
        assertEquals("Ilfov", roResolved.resolvedName)
        assertEquals("RO322", roResolved.countyCode)
        assertEquals("RO", roResolved.countryCode)

        val abroadResolver = CurrentLocationResolver(
            locationBackend = FakeLocationBackend(
                currentFix = LocationFix(42.6977, 23.3219, nowMillis), // Sofia
            ),
            geocoderBackend = FakeGeocoderBackend(present = false),
            countyLocator = countyLocator,
            clock = clock,
        )

        val abroadResolved = abroadResolver.resolve() as LocationLookupResult.Resolved
        assertNull(abroadResolved.resolvedName) // UI falls back to localized "Current location"
        assertNull(abroadResolved.countyCode)
    }

    @Test
    fun geocoderTimeoutStopsAtFiveSecondsAndFallsBackToCountyName() = runTest {
        val resolver = CurrentLocationResolver(
            locationBackend = FakeLocationBackend(
                currentFix = LocationFix(44.4268, 26.1025, nowMillis),
            ),
            geocoderBackend = FakeGeocoderBackend(
                present = true,
                delayMs = 20_000L, // hangs past 5s
            ),
            countyLocator = countyLocator,
            clock = clock,
        )

        val resolved = resolver.resolve() as LocationLookupResult.Resolved
        assertEquals(CurrentLocationResolver.GEOCODER_TIMEOUT_MS, currentTime)
        assertEquals("București", resolved.resolvedName)
        assertEquals("RO321", resolved.countyCode)
    }

    private class FakeLocationBackend(
        private val hasPermission: Boolean = true,
        private val locationEnabled: Boolean = true,
        private val provider: String? = "fused",
        private val currentFix: LocationFix? = null,
        private val currentFixDelayMs: Long = 0L,
        private val lastKnown: LocationFix? = null,
    ) : LocationBackend {
        override fun hasCoarseLocationPermission(): Boolean = hasPermission
        override fun isLocationEnabled(): Boolean = locationEnabled
        override fun bestProvider(): String? = provider
        override suspend fun requestCurrentLocation(provider: String): LocationFix? {
            if (currentFixDelayMs > 0L) delay(currentFixDelayMs)
            return currentFix
        }

        override fun getLastKnownLocation(): LocationFix? = lastKnown
    }

    private class FakeGeocoderBackend(
        private val present: Boolean = true,
        private val result: ReverseGeocodeResult? = null,
        private val delayMs: Long = 0L,
    ) : ReverseGeocoderBackend {
        override fun isPresent(): Boolean = present
        override suspend fun lookup(latitude: Double, longitude: Double): ReverseGeocodeResult? {
            if (delayMs > 0L) delay(delayMs)
            return result
        }
    }
}
