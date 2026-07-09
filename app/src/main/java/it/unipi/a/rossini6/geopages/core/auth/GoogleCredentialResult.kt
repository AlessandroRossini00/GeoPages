package it.unipi.a.rossini6.geopages.core.auth

/**
 * Risultato minimo del flusso Google nativo.
 *
 * @property idToken Token firmato da Google da consegnare al livello remoto per aprire la sessione.
 */
data class GoogleCredentialResult(
    val idToken: String,
)
