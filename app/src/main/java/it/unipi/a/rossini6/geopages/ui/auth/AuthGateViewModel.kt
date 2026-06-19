package it.unipi.a.rossini6.geopages.ui.auth

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.unipi.a.rossini6.geopages.domain.usecase.auth.GetCurrentUserUseCase
import kotlinx.coroutines.launch
/**
 * ViewModel che gestisce il flusso UI di autenticazione e completamento profilo.
 * Prepara UiState/UiEvent e mantiene la logica fuori dal Fragment.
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
