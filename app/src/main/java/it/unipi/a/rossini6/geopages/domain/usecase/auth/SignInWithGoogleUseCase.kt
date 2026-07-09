package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.domain.repository.AuthRepository

/**
 * Coordina l'accesso Google quando il repository gestisce l'intero flusso federato.
 *
 * Esiste accanto al use case con ID token per supportare implementazioni diverse senza
 * vincolare la UI a un solo modo di integrare Google Sign-In.
 *
 * @param authRepository contratto di autenticazione responsabile del flusso federato
 * @sideEffects nessuno direttamente; delega al repository il completamento della sessione
 * @threadSafety stateless; sicuro da condividere tra ViewModel/coroutine
 */
class SignInWithGoogleUseCase(
    private val authRepository: AuthRepository,
) {
    /**
     * Avvia o completa il flusso di accesso Google gestito dal repository.
     *
     * @throws Throwable se il provider Google o il repository auth falliscono
     * @sideEffects può creare una sessione tramite il repository
     * @threadSafety stateless; sicuro da richiamare da coroutine diverse
     */
    suspend operator fun invoke() {
        authRepository.signInWithGoogle()
    }
}
