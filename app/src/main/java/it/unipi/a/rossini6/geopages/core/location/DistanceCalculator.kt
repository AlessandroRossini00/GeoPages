package it.unipi.a.rossini6.geopages.core.location

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
/**
 * Oggetto singleton che gestisce posizione, distanza e risultati legati alla geolocalizzazione.
 */
object DistanceCalculator {
    private const val EARTH_RADIUS_METERS = 6_371_000.0

    fun distanceMeters(
        startLatitude: Double,
        startLongitude: Double,
        endLatitude: Double,
        endLongitude: Double,
    ): Double {
        val startLatRadians = Math.toRadians(startLatitude)
        val endLatRadians = Math.toRadians(endLatitude)
        val deltaLatRadians = Math.toRadians(endLatitude - startLatitude)
        val deltaLngRadians = Math.toRadians(endLongitude - startLongitude)

        val haversine = sin(deltaLatRadians / 2) * sin(deltaLatRadians / 2) +
            cos(startLatRadians) * cos(endLatRadians) *
            sin(deltaLngRadians / 2) * sin(deltaLngRadians / 2)

        val angularDistance = 2 * atan2(sqrt(haversine), sqrt(1 - haversine))
        return EARTH_RADIUS_METERS * angularDistance
    }
}
