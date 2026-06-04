package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.domain.model.UserProfile
import it.unipi.a.rossini6.geopages.domain.repository.AuthRepository

class SignUpUseCase(
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke(email: String, password: String, username: String): UserProfile? {
        if (email.isBlank() || password.length < MIN_PASSWORD_LENGTH) return null
        val cleanUsername = username.trim().ifBlank { email.substringBefore("@") }
        return authRepository.signUp(
            email = email.trim(),
            password = password,
            username = cleanUsername,
        )
    }

    private companion object {
        const val MIN_PASSWORD_LENGTH = 6
    }
}
