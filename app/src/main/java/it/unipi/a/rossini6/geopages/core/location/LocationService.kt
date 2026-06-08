package it.unipi.a.rossini6.geopages.core.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

class LocationService(
    private val context: Context,
) {
    private val locationManager =
        context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    private fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED

    suspend fun getCurrentLocation(): LocationResult {
        if (!hasLocationPermission()) return LocationResult.PermissionMissing

        val providers = enabledProviders()
        if (providers.isEmpty()) return LocationResult.ProviderDisabled

        val lastKnownLocation = bestLastKnownLocation(providers)
        val freshLocation = withTimeoutOrNull(LOCATION_TIMEOUT_MILLIS) {
            requestSingleLocation(providers.first())
        }

        val location = freshLocation ?: lastKnownLocation
        return if (location == null) {
            LocationResult.Unavailable
        } else {
            LocationResult.Success(location.toUserLocation())
        }
    }

    fun getLastKnownLocation(): LocationResult {
        if (!hasLocationPermission()) return LocationResult.PermissionMissing

        val providers = enabledProviders()
        if (providers.isEmpty()) return LocationResult.ProviderDisabled

        val location = bestLastKnownLocation(providers)
        return if (location == null) {
            LocationResult.Unavailable
        } else {
            LocationResult.Success(location.toUserLocation())
        }
    }

    private fun enabledProviders(): List<String> =
        listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { provider ->
                runCatching { locationManager.isProviderEnabled(provider) }.getOrDefault(false)
            }

    private fun bestLastKnownLocation(providers: List<String>): Location? {
        if (!hasLocationPermission()) return null

        return providers
            .mapNotNull { provider ->
                try {
                    locationManager.getLastKnownLocation(provider)
                } catch (_: SecurityException) {
                    null
                }
            }
            .minWithOrNull(
                compareByDescending<Location> { it.time }
                    .thenBy { if (it.hasAccuracy()) it.accuracy else Float.MAX_VALUE },
            )
    }

    private suspend fun requestSingleLocation(provider: String): Location? {
        if (!hasLocationPermission()) return null

        return suspendCancellableCoroutine { continuation ->
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    if (continuation.isActive) {
                        continuation.resume(location)
                    }
                    removeLocationUpdates(this)
                }

                override fun onProviderEnabled(provider: String) = Unit
                override fun onProviderDisabled(provider: String) = Unit
            }

            continuation.invokeOnCancellation {
                removeLocationUpdates(listener)
            }

            try {
                locationManager.requestLocationUpdates(
                    provider,
                    MIN_LOCATION_UPDATE_INTERVAL_MILLIS,
                    MIN_LOCATION_UPDATE_DISTANCE_METERS,
                    listener,
                    Looper.getMainLooper(),
                )
            } catch (_: SecurityException) {
                removeLocationUpdates(listener)
                if (continuation.isActive) continuation.resume(null)
            } catch (_: IllegalArgumentException) {
                removeLocationUpdates(listener)
                if (continuation.isActive) continuation.resume(null)
            }
        }
    }

    private fun removeLocationUpdates(listener: LocationListener) {
        try {
            locationManager.removeUpdates(listener)
        } catch (_: SecurityException) {
            // Permission may be revoked between registration and cleanup.
        }
    }

    private fun Location.toUserLocation(): UserLocation =
        UserLocation(
            latitude = latitude,
            longitude = longitude,
            accuracyMeters = if (hasAccuracy()) accuracy else null,
            capturedAt = time.takeIf { it > 0L } ?: System.currentTimeMillis(),
        )

    private companion object {
        const val LOCATION_TIMEOUT_MILLIS = 10_000L
        const val MIN_LOCATION_UPDATE_INTERVAL_MILLIS = 0L
        const val MIN_LOCATION_UPDATE_DISTANCE_METERS = 0f
    }
}
