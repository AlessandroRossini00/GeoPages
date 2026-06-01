package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.domain.model.UserProfile
import it.unipi.a.rossini6.geopages.domain.repository.AuthRepository

class CreateLocalUserUseCase(
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke(userProfile: UserProfile) {
        authRepository.createLocalUser(userProfile)
    }
}
