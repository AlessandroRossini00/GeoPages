package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.domain.repository.AuthRepository

/**
 * Coordina l'accesso Google quando la UI ha già ottenuto un ID token.
 *
 * Il use case evita che ViewModel e Fragment conoscano il dettaglio con cui il token
 * federato viene convertito in una sessione applicativa.
 *
 * @param authRepository contratto di autenticazione responsabile della sessione remota
 * @sideEffects nessuno direttamente; delega al repository la creazione della sessione
 * @threadSafety stateless; sicuro da condividere tra ViewModel/coroutine
 */
class SignInWithGoogleIdTokenUseCase(
    private val authRepository: AuthRepository,
) {
    /**
     * Converte un ID token Google in una sessione applicativa.
     *
     * @param idToken token Google ricevuto dal provider Android
     * @throws Throwable se il token è rifiutato o il repository non può creare la sessione
     * @sideEffects può creare o aggiornare la sessione auth tramite il repository
     * @threadSafety stateless; sicuro da richiamare da coroutine diverse
     */
    suspend operator fun invoke(idToken: String) {
        authRepository.signInWithGoogleIdToken(idToken = idToken)
    }
}
