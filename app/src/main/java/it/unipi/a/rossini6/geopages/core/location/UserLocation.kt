package it.unipi.a.rossini6.geopages.core.location

data class UserLocation(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float?,
    val capturedAt: Long,
)

