package it.unipi.a.rossini6.geopages.core.location
/**
 * User Location gestisce posizione, distanza e risultati legati alla geolocalizzazione.
 */
data class UserLocation(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float?,
    val capturedAt: Long,
)

