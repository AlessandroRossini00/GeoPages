package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.domain.model.UserProfile
import it.unipi.a.rossini6.geopages.domain.repository.ProfileRepository

class CreateLocalUserUseCase(
    private val profileRepository: ProfileRepository,
) {
    suspend operator fun invoke(userProfile: UserProfile) {
        profileRepository.saveProfile(userProfile)
    }
}
