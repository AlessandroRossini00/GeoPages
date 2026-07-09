package it.unipi.a.rossini6.geopages.core.location

/**
 * Risultato tipizzato delle richieste di localizzazione.
 *
 * Usare una sealed interface evita eccezioni nel flusso UI: ogni schermata può
 * distinguere permessi mancanti, provider disabilitati e assenza temporanea di fix.
 */
sealed interface LocationResult {
    /**
     * Posizione ottenuta correttamente.
     *
     * @property location Coordinate normalizzate per il dominio dell'app.
     */
    data class Success(val location: UserLocation) : LocationResult

    /** Permessi di localizzazione non concessi o revocati durante la richiesta. */
    data object PermissionMissing : LocationResult

    /** Nessun provider utile, come GPS o rete, risulta attivo sul dispositivo. */
    data object ProviderDisabled : LocationResult

    /** Provider disponibili ma nessuna posizione ottenuta entro il timeout previsto. */
    data object Unavailable : LocationResult
}
