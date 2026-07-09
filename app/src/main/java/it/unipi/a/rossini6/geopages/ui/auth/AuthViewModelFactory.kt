package it.unipi.a.rossini6.geopages.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import it.unipi.a.rossini6.geopages.di.AppModule

/**
 * Factory manuale per costruire `AuthViewModel` con i use case dell'`AppModule`.
 *
 * Manteniamo la factory vicino alla schermata perché il progetto usa DI manuale: i
 * Fragment non devono conoscere il costruttore completo del ViewModel né assemblare
 * direttamente i singoli use case.
 *
 * @param appModule contenitore applicativo da cui recuperare i use case auth
 * @sideEffects nessuno oltre alla creazione del ViewModel richiesto
 * @threadSafety segue il contratto di `ViewModelProvider.Factory`
 */
class AuthViewModelFactory(
    private val appModule: AppModule,
) : ViewModelProvider.Factory {
    /**
     * Crea l'istanza di `AuthViewModel` richiesta dal Fragment.
     *
     * @param modelClass classe richiesta da `ViewModelProvider`
     * @return ViewModel configurato con i use case auth
     * @throws ClassCastException se la factory viene usata per un ViewModel non compatibile
     * @sideEffects nessuno oltre all'allocazione del ViewModel
     * @threadSafety demandata a `ViewModelProvider`
     */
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
