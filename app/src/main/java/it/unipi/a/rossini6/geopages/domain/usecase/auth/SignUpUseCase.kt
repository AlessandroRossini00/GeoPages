package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.domain.repository.AuthRepository
/**
 * Use case che racchiude una regola applicativa riusabile dai ViewModel.
 * I ViewModel lo usano per non duplicare regole applicative nella UI.
 */
class SignUpUseCase(
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke(email: String, password: String, username: String) {
        require(email.isNotBlank()) {
            "Inserisci un'email valida."
        }
        require(password.length >= MIN_PASSWORD_LENGTH) {
            "La password deve contenere almeno $MIN_PASSWORD_LENGTH caratteri."
        }
        val cleanUsername = username.trim().ifBlank { email.substringBefore("@") }
        authRepository.signUp(
            email = email.trim(),
            password = password,
            username = cleanUsername,
        )
    }

    private companion object {
        const val MIN_PASSWORD_LENGTH = 6
    }
}
