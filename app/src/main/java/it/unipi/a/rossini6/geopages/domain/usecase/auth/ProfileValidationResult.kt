package it.unipi.a.rossini6.geopages.domain.usecase.auth

/**
 * Risultato tipizzato della validazione profilo.
 *
 * Il sealed result rende espliciti i due esiti possibili senza lanciare eccezioni per
 * input utente non validi. Questo mantiene la UI semplice: deve solo mappare `Invalid`
 * in un messaggio e usare i valori normalizzati di `Valid`.
 */
sealed interface ProfileValidationResult {
    /**
     * Campi profilo validi e normalizzati.
     *
     * @property username username già normalizzato secondo le regole del dominio
     * @property fullName nome completo senza spazi esterni
     * @property birthDate data di nascita validata
     * @property avatarUri URI avatar non vuoto
     */
    data class Valid(
        val username: String,
        val fullName: String,
        val birthDate: String,
        val avatarUri: String,
    ) : ProfileValidationResult

    /**
     * Errore di validazione del profilo.
     *
     * @property error motivo tipizzato del fallimento, pensato per essere tradotto dalla UI
     */
    data class Invalid(
        val error: ProfileValidationError,
    ) : ProfileValidationResult
}
