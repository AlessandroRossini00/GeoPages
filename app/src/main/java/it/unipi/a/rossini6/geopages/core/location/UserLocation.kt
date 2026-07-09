package it.unipi.a.rossini6.geopages.core.location

/**
 * Posizione utente normalizzata per il resto dell'app.
 *
 * Non espone direttamente `android.location.Location`, così domain e ViewModel
 * non dipendono dalle API Android e possono essere testati più facilmente.
 *
 * @property latitude Latitudine in gradi decimali.
 * @property longitude Longitudine in gradi decimali.
 * @property accuracyMeters Accuratezza dichiarata dal provider, se disponibile.
 * @property capturedAt Timestamp della lettura usato per capire quanto è recente.
 */
data class UserLocation(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float?,
    val capturedAt: Long,
)
