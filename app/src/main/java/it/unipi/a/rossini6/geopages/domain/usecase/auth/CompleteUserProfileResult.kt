package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.domain.model.UserProfile

/**
 * Esito tipizzato del completamento profilo.
 *
 * Il risultato separa errori di validazione, conflitto username e successo di salvataggio.
 * La UI può così reagire senza interpretare eccezioni o stringhe provenienti dal dominio.
 */
sealed interface CompleteUserProfileResult {
    /**
     * Profilo completato e salvato correttamente.
     *
     * @property userProfile profilo aggiornato con i dati validati
     */
    data class Success(
        val userProfile: UserProfile,
    ) : CompleteUserProfileResult

    /**
     * Completamento interrotto perché uno o più campi non rispettano le regole del dominio.
     *
     * @property error motivo tipizzato da mostrare o tradurre nella UI
     */
    data class ValidationError(
        val error: ProfileValidationError,
    ) : CompleteUserProfileResult

    /**
     * Username già associato a un altro profilo.
     *
     * È distinto dagli errori di formato perché dipende dallo stato persistito, non solo
     * dal valore inserito dall'utente.
     */
    data object UsernameAlreadyUsed : CompleteUserProfileResult
}
