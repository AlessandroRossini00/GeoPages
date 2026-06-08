package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.domain.repository.AuthRepository

class SignInUseCase(
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke(email: String, password: String) {
        require(email.isNotBlank() && password.isNotBlank()) {
            "Inserisci email e password."
        }
        authRepository.signIn(email = email.trim(), password = password)
    }
}
