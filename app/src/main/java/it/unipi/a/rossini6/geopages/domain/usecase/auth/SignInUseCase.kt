package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.domain.model.UserProfile
import it.unipi.a.rossini6.geopages.domain.repository.AuthRepository

class SignInUseCase(
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke(email: String, password: String): UserProfile? {
        if (email.isBlank() || password.isBlank()) return null
        return authRepository.signIn(email = email.trim(), password = password)
    }
}
