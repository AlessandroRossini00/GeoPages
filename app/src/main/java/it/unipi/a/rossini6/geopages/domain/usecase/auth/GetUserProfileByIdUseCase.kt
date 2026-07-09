package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.domain.model.UserProfile
import it.unipi.a.rossini6.geopages.domain.repository.ProfileRepository

/**
 * Recupera un profilo tramite identificativo dominio.
 *
 * Il use case normalizza l'input vuoto a `null` per evitare query inutili e mantenere
 * nei ViewModel un contratto semplice: id non valido significa profilo assente.
 *
 * @param profileRepository repository dei profili
 * @sideEffects nessuno direttamente; il repository può aggiornare cache locali
 * @threadSafety stateless; sicuro da condividere tra ViewModel/coroutine
 */
class GetUserProfileByIdUseCase(
    private val profileRepository: ProfileRepository,
) {
    /**
     * Cerca il profilo associato all'id indicato.
     *
     * @param id identificativo del profilo; spazi esterni vengono ignorati
     * @return profilo trovato, oppure `null` se l'id è vuoto o inesistente
     * @throws Throwable se il repository non riesce a completare la lettura
     * @sideEffects può leggere o aggiornare cache tramite il repository
     * @threadSafety stateless; sicuro da richiamare da coroutine diverse
     */
    suspend operator fun invoke(id: String): UserProfile? {
        if (id.isBlank()) return null
        return profileRepository.getById(id.trim())
    }
}
