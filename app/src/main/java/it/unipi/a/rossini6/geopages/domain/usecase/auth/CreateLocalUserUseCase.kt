package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.data.repository.LocalAuthRepository

import it.unipi.a.rossini6.geopages.domain.model.UserProfile

class CreateLocalUserUseCase(
    private val authRepository: LocalAuthRepository,
) {
    suspend operator fun invoke(userProfile: UserProfile) {
        authRepository.createLocalUser(userProfile)
    }
}
