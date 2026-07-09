package it.unipi.a.rossini6.geopages.core.location

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Utility per calcolare distanze geografiche in metri.
 *
 * GeoPages usa queste distanze per applicare regole di business locali, ad esempio
 * impedire di creare diari troppo vicini o verificare se l'utente può scrivere una pagina.
 */
object DistanceCalculator {
    private const val EARTH_RADIUS_METERS = 6_371_000.0

    /**
     * Calcola la distanza approssimata tra due coordinate con la formula di Haversine.
     *
     * @param startLatitude Latitudine iniziale usata nel calcolo della distanza.
     * @param startLongitude Longitudine iniziale usata nel calcolo della distanza.
     * @param endLatitude Latitudine finale usata nel calcolo della distanza.
     * @param endLongitude Longitudine finale usata nel calcolo della distanza.
     * @return Distanza stimata in metri.
     */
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
