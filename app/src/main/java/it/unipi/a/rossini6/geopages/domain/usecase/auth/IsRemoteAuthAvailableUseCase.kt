package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.domain.repository.AuthRepository

class IsRemoteAuthAvailableUseCase(
    private val authRepository: AuthRepository,
) {
    operator fun invoke(): Boolean =
        authRepository.isRemoteAuthAvailable
}
