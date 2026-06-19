package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.domain.model.UserProfile
import it.unipi.a.rossini6.geopages.domain.repository.ProfileRepository
/**
 * Use case che racchiude una regola applicativa riusabile dai ViewModel.
 * I ViewModel lo usano per non duplicare regole applicative nella UI.
 */
class GetUserProfileByIdUseCase(
    private val profileRepository: ProfileRepository,
) {
    suspend operator fun invoke(id: String): UserProfile? {
        if (id.isBlank()) return null
        return profileRepository.getById(id.trim())
    }
}
