package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.domain.model.UserProfile
import it.unipi.a.rossini6.geopages.domain.repository.ProfileRepository

/**
 * Salva un profilo locale nel repository dei profili.
 *
 * Il use case resta sottile perché la scelta importante è architetturale: i ViewModel
 * non devono scrivere direttamente sul repository, così la creazione utente resta
 * componibile con `GetOrCreateLocalUserUseCase`.
 *
 * @param profileRepository repository dei profili usato per persistere l'utente locale
 * @sideEffects nessuno direttamente; delega al repository la scrittura del profilo
 * @threadSafety stateless; sicuro da condividere tra ViewModel/coroutine
 */
class CreateLocalUserUseCase(
    private val profileRepository: ProfileRepository,
) {
    /**
     * Persiste il profilo fornito.
     *
     * @param userProfile profilo già costruito dal chiamante o da un use case composito
     * @throws Throwable se il repository non riesce a salvare il profilo
     * @sideEffects scrive il profilo tramite il repository
     * @threadSafety stateless; sicuro da richiamare da coroutine diverse
     */
    suspend operator fun invoke(userProfile: UserProfile) {
        profileRepository.saveProfile(userProfile)
    }
}
