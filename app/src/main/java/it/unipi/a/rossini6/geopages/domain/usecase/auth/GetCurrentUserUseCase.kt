package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.domain.model.UserProfile
import it.unipi.a.rossini6.geopages.domain.repository.ProfileRepository

class GetCurrentUserUseCase(
    private val profileRepository: ProfileRepository,
) {
    suspend operator fun invoke(): UserProfile? =
        profileRepository.getCurrentUser()
}
