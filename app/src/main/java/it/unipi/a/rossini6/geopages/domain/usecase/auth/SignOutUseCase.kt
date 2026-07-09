package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.domain.repository.AuthRepository

/**
 * Coordina la chiusura della sessione utente.
 *
 * Il use case mantiene la UI separata dal repository concreto, che può dover invalidare
 * sessioni remote, token persistiti o stato locale dell'utente corrente.
 *
 * @param authRepository contratto di autenticazione responsabile della pulizia sessione
 * @sideEffects nessuno direttamente; delega al repository l'invalidazione della sessione
 * @threadSafety stateless; sicuro da condividere tra ViewModel/coroutine
 */
class SignOutUseCase(
    private val authRepository: AuthRepository,
) {
    /**
     * Termina la sessione dell'utente corrente.
     *
     * @throws Throwable se il repository non riesce a invalidare sessione o stato locale
     * @sideEffects può cancellare token o stato utente tramite il repository
     * @threadSafety stateless; sicuro da richiamare da coroutine diverse
     */
    suspend operator fun invoke() {
        authRepository.signOut()
    }
}
