package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.domain.model.UserProfile
import it.unipi.a.rossini6.geopages.domain.repository.ProfileRepository

/**
 * Recupera il profilo associato all'utente corrente.
 *
 * Incapsula il concetto di "utente corrente" dietro il repository, così il resto del
 * dominio non deve sapere se deriva da sessione remota, store locale o fallback offline.
 *
 * @param profileRepository repository responsabile della risoluzione del profilo corrente
 * @sideEffects nessuno direttamente; il repository può aggiornare cache locali
 * @threadSafety stateless; sicuro da condividere tra ViewModel/coroutine
 */
class GetCurrentUserUseCase(
    private val profileRepository: ProfileRepository,
) {
    /**
     * Restituisce il profilo corrente, se disponibile.
     *
     * @return profilo corrente, oppure `null` se non esiste un utente selezionato/autenticato
     * @throws Throwable se il repository non riesce a leggere lo stato utente
     * @sideEffects può leggere o aggiornare cache tramite il repository
     * @threadSafety stateless; sicuro da richiamare da coroutine diverse
     */
    suspend operator fun invoke(): UserProfile? =
        profileRepository.getCurrentUser()
}
