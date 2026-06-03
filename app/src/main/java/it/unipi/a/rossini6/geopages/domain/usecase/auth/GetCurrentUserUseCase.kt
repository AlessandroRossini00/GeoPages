package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.data.repository.LocalAuthRepository

import it.unipi.a.rossini6.geopages.domain.model.UserProfile

class GetCurrentUserUseCase(
    private val authRepository: LocalAuthRepository,
) {
    suspend operator fun invoke(): UserProfile? =
        authRepository.getCurrentUser()
}
