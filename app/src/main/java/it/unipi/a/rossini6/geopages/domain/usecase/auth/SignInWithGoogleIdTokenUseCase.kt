package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.domain.repository.AuthRepository

class SignInWithGoogleIdTokenUseCase(
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke(idToken: String) {
        authRepository.signInWithGoogleIdToken(idToken = idToken)
    }
}
