package io.github.chiciota.cirrus.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

@Singleton
class AndroidLocationBackend @Inject constructor(
    @ApplicationContext private val context: Context,
) : LocationBackend {

    private val locationManager: LocationManager?
        get() = context.getSystemService(LocationManager::class.java)

    override fun hasCoarseLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

    override fun isLocationEnabled(): Boolean {
        val lm = locationManager ?: return false
        return LocationManagerCompat.isLocationEnabled(lm)
    }

    override fun bestProvider(): String? {
        val lm = locationManager ?: return null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val fused = LocationManager.FUSED_PROVIDER
            if (lm.allProviders.contains(fused) && lm.isProviderEnabled(fused)) {
                return fused
            }
        }
        val network = LocationManager.NETWORK_PROVIDER
        if (lm.allProviders.contains(network) && lm.isProviderEnabled(network)) {
            return network
        }
        return null
    }

    @SuppressLint("MissingPermission")
    override suspend fun requestCurrentLocation(provider: String): LocationFix? {
        if (!hasCoarseLocationPermission()) return null
        val lm = locationManager ?: return null

        return suspendCancellableCoroutine { continuation ->
            val signal = CancellationSignal()
            continuation.invokeOnCancellation { signal.cancel() }
            try {
                LocationManagerCompat.getCurrentLocation(
                    lm,
                    provider,
                    signal,
                    ContextCompat.getMainExecutor(context),
                ) { location: Location? ->
                    if (continuation.isActive) {
                        continuation.resume(location?.toLocationFix())
                    }
                }
            } catch (_: SecurityException) {
                if (continuation.isActive) continuation.resume(null)
            } catch (_: IllegalArgumentException) {
                if (continuation.isActive) continuation.resume(null)
            }
        }
    }

    @SuppressLint("MissingPermission")
    override fun getLastKnownLocation(): LocationFix? {
        if (!hasCoarseLocationPermission()) return null
        val lm = locationManager ?: return null
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.NETWORK_PROVIDER)
        }
        var freshest: Location? = null
        for (provider in providers) {
            if (!lm.allProviders.contains(provider)) continue
            val candidate = try {
                lm.getLastKnownLocation(provider)
            } catch (_: SecurityException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
            if (candidate != null && (freshest == null || candidate.time > freshest.time)) {
                freshest = candidate
            }
        }
        return freshest?.toLocationFix()
    }

    private fun Location.toLocationFix(): LocationFix = LocationFix(
        latitude = latitude,
        longitude = longitude,
        timeEpochMillis = time,
    )
}

@Singleton
class AndroidReverseGeocoderBackend @Inject constructor(
    @ApplicationContext private val context: Context,
) : ReverseGeocoderBackend {

    override fun isPresent(): Boolean = Geocoder.isPresent()

    override suspend fun lookup(latitude: Double, longitude: Double): ReverseGeocodeResult? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.getDefault())

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { continuation ->
                try {
                    geocoder.getFromLocation(
                        latitude,
                        longitude,
                        1,
                        object : Geocoder.GeocodeListener {
                            override fun onGeocode(addresses: MutableList<Address>) {
                                if (continuation.isActive) {
                                    continuation.resume(addresses.firstOrNull()?.toResult())
                                }
                            }

                            override fun onError(errorMessage: String?) {
                                if (continuation.isActive) {
                                    continuation.resume(null)
                                }
                            }
                        },
                    )
                } catch (_: Throwable) {
                    if (continuation.isActive) continuation.resume(null)
                }
            }
        } else {
            withContext(Dispatchers.IO) {
                try {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()?.toResult()
                } catch (_: Throwable) {
                    null
                }
            }
        }
    }

    private fun Address.toResult(): ReverseGeocodeResult {
        val city = locality
            ?: subAdminArea
            ?: adminArea
        return ReverseGeocodeResult(
            cityName = city?.trim()?.takeIf { it.isNotEmpty() },
            countryCode = countryCode?.trim()?.takeIf { it.isNotEmpty() },
        )
    }
}
