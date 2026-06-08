package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.domain.model.UserProfile
import it.unipi.a.rossini6.geopages.domain.repository.ProfileRepository

class GetUserProfileByUsernameUseCase(
    private val profileRepository: ProfileRepository,
) {
    suspend operator fun invoke(username: String): UserProfile? {
        if (username.isBlank()) return null
        return profileRepository.getByUsername(username.trim())
    }
}
