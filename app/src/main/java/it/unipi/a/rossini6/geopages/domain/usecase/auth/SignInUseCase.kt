package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.domain.repository.AuthRepository

/**
 * Coordina l'accesso tramite email e password.
 *
 * Il use case mantiene nel dominio la validazione minima richiesta prima di chiamare
 * il repository, così la UI non deve duplicare controlli e messaggi di errore.
 *
 * @param authRepository contratto di autenticazione usato senza esporre SDK o storage sessione
 * @sideEffects nessuno direttamente; delega al repository la creazione della sessione
 * @threadSafety stateless; sicuro da condividere tra ViewModel/coroutine
 */
class SignInUseCase(
    private val authRepository: AuthRepository,
) {
    /**
     * Autentica l'utente dopo aver verificato che le credenziali non siano vuote.
     *
     * @param email email inserita dall'utente; viene normalizzata rimuovendo spazi esterni
     * @param password password inserita dall'utente; non viene modificata per preservarne il valore esatto
     * @throws IllegalArgumentException se email o password sono vuote
     * @throws Throwable se il repository non riesce a completare l'autenticazione
     * @sideEffects può creare una sessione tramite il repository
     * @threadSafety stateless; sicuro da richiamare da coroutine diverse
     */
    suspend operator fun invoke(email: String, password: String) {
        require(email.isNotBlank() && password.isNotBlank()) {
            "Inserisci email e password."
        }
        authRepository.signIn(email = email.trim(), password = password)
    }
}
