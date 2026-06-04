package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.domain.repository.AuthRepository

class HasRemoteSessionUseCase(
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke(): Boolean =
        authRepository.hasRemoteSession()
}
