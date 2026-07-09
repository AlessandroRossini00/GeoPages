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

/**
 * Servizio centrale per recuperare la posizione dell'utente.
 *
 * La classe incapsula controlli permessi, provider Android e gestione delle
 * `SecurityException`, così i Fragment possono ragionare solo su [LocationResult]
 * senza conoscere i dettagli di `LocationManager`.
 */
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

    /**
     * Recupera una posizione adatta al rendering della UI.
     *
     * Prova prima una lettura fresca, ma accetta la migliore posizione già nota
     * se il timeout scade. Questo compromesso rende mappa e schermate più rapide
     * senza bloccare l'utente quando il GPS è lento.
     *
     * @return [LocationResult.Success] con coordinate disponibili, oppure uno
     * stato esplicito per permessi mancanti, provider disabilitati o posizione non disponibile.
     */
    suspend fun getCurrentLocation(): LocationResult {
        if (!hasLocationPermission()) return LocationResult.PermissionMissing

        val providers = enabledProviders()
        if (providers.isEmpty()) return LocationResult.ProviderDisabled

        // Usata quando la UI deve essere rapida: prova una posizione fresca,
        // ma se il GPS è lento ricade sulla migliore posizione già nota.
        val lastKnownLocation = bestLastKnownLocation(providers)
        val freshLocation = withTimeoutOrNull(LOCATION_TIMEOUT_MILLIS) {
            requestSingleLocation(providers)
        }

        val location = freshLocation ?: lastKnownLocation
        return if (location == null) {
            LocationResult.Unavailable
        } else {
            LocationResult.Success(location.toUserLocation())
        }
    }

    /**
     * Recupera una posizione corrente senza fallback alla cache.
     *
     * È pensata per azioni che salvano dati geolocalizzati, come creare un diario
     * o una pagina. Usare una posizione vecchia in questi casi potrebbe associare
     * il contenuto a un luogo sbagliato.
     *
     * @return [LocationResult.Success] solo se viene ottenuta una lettura fresca.
     */
    suspend fun getFreshCurrentLocation(): LocationResult {
        if (!hasLocationPermission()) return LocationResult.PermissionMissing

        val providers = enabledProviders()
        if (providers.isEmpty()) return LocationResult.ProviderDisabled

        // Usata per azioni sensibili alla posizione, come creare un diario:
        // non accetta fallback vecchi per evitare di salvare coordinate lontane.
        val freshLocation = withTimeoutOrNull(LOCATION_TIMEOUT_MILLIS) {
            requestSingleLocation(providers)
        }

        return if (freshLocation == null) {
            LocationResult.Unavailable
        } else {
            LocationResult.Success(freshLocation.toUserLocation())
        }
    }

    /**
     * Restituisce la migliore posizione già nota senza richiedere aggiornamenti.
     *
     * È utile per inizializzare velocemente la mappa prima che arrivi una lettura
     * più aggiornata.
     *
     * @return Risultato della cache di sistema o stato di errore gestibile dalla UI.
     */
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

        // Preferiamo la posizione più recente e, a parità , quella più accurata.
        // I provider possono lanciare SecurityException se i permessi cambiano durante la lettura.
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

    private suspend fun requestSingleLocation(providers: List<String>): Location? {
        if (!hasLocationPermission()) return null

        return suspendCancellableCoroutine { continuation ->
            val listeners = mutableListOf<LocationListener>()

            fun cleanup() {
                listeners.forEach(::removeLocationUpdates)
            }

            providers.forEach { provider ->
                val listener = object : LocationListener {
                    /**
                     * Riceve la prima posizione prodotta da uno dei provider registrati.
                     *
                     * @param location Posizione Android restituita dal provider.
                     */
                    override fun onLocationChanged(location: Location) {
                        // Vince il primo provider che risponde. Dopo la prima posizione
                        // puliamo tutti i listener per non consumare batteria inutilmente.
                        if (continuation.isActive) {
                            continuation.resume(location)
                        }
                        cleanup()
                    }

                    override fun onProviderEnabled(provider: String) = Unit
                    override fun onProviderDisabled(provider: String) = Unit
                }

                try {
                    locationManager.requestLocationUpdates(
                        provider,
                        MIN_LOCATION_UPDATE_INTERVAL_MILLIS,
                        MIN_LOCATION_UPDATE_DISTANCE_METERS,
                        listener,
                        Looper.getMainLooper(),
                    )
                    listeners += listener
                } catch (_: SecurityException) {
                    removeLocationUpdates(listener)
                } catch (_: IllegalArgumentException) {
                    removeLocationUpdates(listener)
                }
            }

            continuation.invokeOnCancellation { cleanup() }

            if (listeners.isEmpty()) {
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
