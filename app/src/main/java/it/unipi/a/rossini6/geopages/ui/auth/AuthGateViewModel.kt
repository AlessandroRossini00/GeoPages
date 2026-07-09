package it.unipi.a.rossini6.geopages.ui.auth

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.unipi.a.rossini6.geopages.domain.usecase.auth.GetCurrentUserUseCase
import kotlinx.coroutines.launch

/**
 * ViewModel che decide la destinazione iniziale del flusso auth.
 *
 * Il gate evita che l'Activity o il Fragment iniziale conoscano i dettagli del profilo:
 * se manca un utente mostra auth, se il profilo è incompleto apre onboarding, altrimenti
 * entra direttamente nell'app principale.
 *
 * @param getCurrentUser use case usato per leggere il profilo corrente
 * @sideEffects aggiorna `destination` dopo la lettura del profilo
 * @threadSafety la lettura avviene nel `viewModelScope`; osservare da lifecycle owner UI
 */
class AuthGateViewModel(
    private val getCurrentUser: GetCurrentUserUseCase,
) : ViewModel() {
    private val _destination = MutableLiveData<AuthGateDestination>()
    val destination: LiveData<AuthGateDestination> = _destination

    init {
        viewModelScope.launch {
            val profile = getCurrentUser()
            _destination.value = when {
                profile == null -> AuthGateDestination.Auth
                profile.isComplete -> AuthGateDestination.Main
                else -> AuthGateDestination.CompleteProfile
            }
        }
    }
}
