package it.unipi.a.rossini6.geopages.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import it.unipi.a.rossini6.geopages.di.AppModule
/**
 * Auth View Model Factory gestisce il flusso UI di autenticazione e completamento profilo.
 */
class AuthViewModelFactory(
    private val appModule: AppModule,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return AuthViewModel(
            getCurrentUser = appModule.getCurrentUserUseCase,
            isRemoteAuthAvailable = appModule.isRemoteAuthAvailableUseCase,
            hasRemoteSession = appModule.hasRemoteSessionUseCase,
            signIn = appModule.signInUseCase,
            signUp = appModule.signUpUseCase,
            signInWithGoogle = appModule.signInWithGoogleUseCase,
            signInWithGoogleIdToken = appModule.signInWithGoogleIdTokenUseCase,
        ) as T
    }
}
