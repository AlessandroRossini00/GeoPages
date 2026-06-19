package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.domain.repository.AuthRepository
/**
 * Use case che racchiude una regola applicativa riusabile dai ViewModel.
 * I ViewModel lo usano per non duplicare regole applicative nella UI.
 */
class SignInWithGoogleIdTokenUseCase(
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke(idToken: String) {
        authRepository.signInWithGoogleIdToken(idToken = idToken)
    }
}
