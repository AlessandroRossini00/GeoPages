package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.domain.model.UserProfile
import it.unipi.a.rossini6.geopages.domain.repository.ProfileRepository

/**
 * Recupera un profilo tramite username pubblico.
 *
 * Il use case evita query per username vuoti e lascia al repository la risoluzione tra
 * cache locale e sorgente remota.
 *
 * @param profileRepository repository dei profili
 * @sideEffects nessuno direttamente; il repository può aggiornare cache locali
 * @threadSafety stateless; sicuro da condividere tra ViewModel/coroutine
 */
class GetUserProfileByUsernameUseCase(
    private val profileRepository: ProfileRepository,
) {
    /**
     * Cerca il profilo associato allo username indicato.
     *
     * @param username username pubblico; spazi esterni vengono ignorati
     * @return profilo trovato, oppure `null` se lo username è vuoto o inesistente
     * @throws Throwable se il repository non riesce a completare la lettura
     * @sideEffects può leggere o aggiornare cache tramite il repository
     * @threadSafety stateless; sicuro da richiamare da coroutine diverse
     */
    suspend operator fun invoke(username: String): UserProfile? {
        if (username.isBlank()) return null
        return profileRepository.getByUsername(username.trim())
    }
}
