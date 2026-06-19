package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.domain.model.UserProfile
import it.unipi.a.rossini6.geopages.domain.repository.ProfileRepository
/**
 * Use case che racchiude una regola applicativa riusabile dai ViewModel.
 * I ViewModel lo usano per non duplicare regole applicative nella UI.
 */
class CreateLocalUserUseCase(
    private val profileRepository: ProfileRepository,
) {
    suspend operator fun invoke(userProfile: UserProfile) {
        profileRepository.saveProfile(userProfile)
    }
}
