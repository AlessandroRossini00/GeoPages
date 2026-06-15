package it.unipi.a.rossini6.geopages.core.location

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DistanceCalculatorTest {
    @Test
    fun distanceMeters_samePoint_returnsZero() {
        val distance = DistanceCalculator.distanceMeters(
            startLatitude = 43.7160,
            startLongitude = 10.4017,
            endLatitude = 43.7160,
            endLongitude = 10.4017,
        )

        assertEquals(0.0, distance, 0.01)
    }

    @Test
    fun distanceMeters_nearbyCoordinates_returnsExpectedApproximation() {
        val distance = DistanceCalculator.distanceMeters(
            startLatitude = 43.7160,
            startLongitude = 10.4017,
            endLatitude = 43.7165,
            endLongitude = 10.4017,
        )

        assertTrue(distance in 55.0..57.0)
    }
}
