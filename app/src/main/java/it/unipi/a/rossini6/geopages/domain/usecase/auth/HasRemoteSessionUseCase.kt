package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.domain.repository.AuthRepository

/**
 * Verifica se l'app dispone di una sessione remota utilizzabile.
 *
 * Il controllo resta nel dominio perché più flussi possono aver bisogno della stessa
 * decisione prima di avviare sync, refresh remoti o schermate protette.
 *
 * @param authRepository contratto di autenticazione da interrogare
 * @sideEffects nessuno direttamente; il repository può ripristinare token persistiti
 * @threadSafety stateless; sicuro da condividere tra ViewModel/coroutine
 */
class HasRemoteSessionUseCase(
    private val authRepository: AuthRepository,
) {
    /**
     * Restituisce lo stato della sessione remota corrente.
     *
     * @return `true` se esiste una sessione remota valida o ripristinabile
     * @throws Throwable se il repository non riesce a leggere lo stato auth
     * @sideEffects può leggere o ripristinare sessioni persistite tramite il repository
     * @threadSafety stateless; sicuro da richiamare da coroutine diverse
     */
    suspend operator fun invoke(): Boolean =
        authRepository.hasRemoteSession()
}
