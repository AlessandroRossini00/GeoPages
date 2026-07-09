package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.domain.repository.AuthRepository

/**
 * Espone al dominio se l'autenticazione remota è configurata nella build corrente.
 *
 * Il use case consente ai ViewModel di scegliere il flusso corretto senza leggere
 * direttamente configurazioni, `BuildConfig` o dettagli del client remoto.
 *
 * @param authRepository repository che conosce la disponibilità del provider remoto
 * @sideEffects nessuno
 * @threadSafety stateless; sicuro da condividere tra ViewModel/coroutine
 */
class IsRemoteAuthAvailableUseCase(
    private val authRepository: AuthRepository,
) {
    /**
     * Indica se il provider auth remoto può essere usato.
     *
     * @return `true` quando la build ha configurazione remota valida
     * @sideEffects nessuno
     * @threadSafety stateless
     */
    operator fun invoke(): Boolean =
        authRepository.isRemoteAuthAvailable
}
