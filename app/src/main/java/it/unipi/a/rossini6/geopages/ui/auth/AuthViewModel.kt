package it.unipi.a.rossini6.geopages.ui.auth

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.util.Log
import it.unipi.a.rossini6.geopages.domain.usecase.auth.GetCurrentUserUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.HasRemoteSessionUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.IsRemoteAuthAvailableUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.SignInUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.SignInWithGoogleIdTokenUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.SignInWithGoogleUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.SignUpUseCase
import kotlinx.coroutines.launch
/**
 * ViewModel che gestisce il flusso UI di autenticazione e completamento profilo.
 * Prepara UiState/UiEvent e mantiene la logica fuori dal Fragment.
 */
class AuthViewModel(
    private val getCurrentUser: GetCurrentUserUseCase,
    private val isRemoteAuthAvailable: IsRemoteAuthAvailableUseCase,
    private val hasRemoteSession: HasRemoteSessionUseCase,
    private val signIn: SignInUseCase,
    private val signUp: SignUpUseCase,
    private val signInWithGoogle: SignInWithGoogleUseCase,
    private val signInWithGoogleIdToken: SignInWithGoogleIdTokenUseCase,
) : ViewModel() {
    private val _uiState = MutableLiveData(
        AuthUiState(isRemoteAuthAvailable = isRemoteAuthAvailable()),
    )
    val uiState: LiveData<AuthUiState> = _uiState

    init {
        viewModelScope.launch {
            val profile = getCurrentUser()
            if (hasRemoteSession() && profile?.isComplete == true) {
                _uiState.value = currentState().copy(isAuthenticated = true)
            }
        }
    }

    fun onEmailChanged(email: String) {
        _uiState.value = currentState().copy(email = email, errorMessage = null)
    }

    fun onPasswordChanged(password: String) {
        _uiState.value = currentState().copy(password = password, errorMessage = null)
    }

    fun onConfirmPasswordChanged(confirmPassword: String) {
        _uiState.value = currentState().copy(confirmPassword = confirmPassword, errorMessage = null)
    }

    fun onUsernameChanged(username: String) {
        _uiState.value = currentState().copy(username = username, errorMessage = null)
    }

    fun signIn() {
        val state = currentState()
        if (!state.isRemoteAuthAvailable) {
            _uiState.value = state.copy(errorMessage = "Configura Supabase prima di fare login.")
            return
        }
        submit {
            signIn(email = state.email, password = state.password)
        }
    }

    fun signUp() {
        val state = currentState()
        if (!state.isRemoteAuthAvailable) {
            _uiState.value = state.copy(errorMessage = "Configura Supabase prima di registrarti.")
            return
        }
        if (state.password != state.confirmPassword) {
            _uiState.value = state.copy(errorMessage = "Le password non coincidono.")
            return
        }
        submit {
            signUp(
                email = state.email,
                password = state.password,
                username = state.username,
            )
        }
    }

    fun signInWithGoogle() {
        val state = currentState()
        if (state.isLoading) return

        if (!state.isRemoteAuthAvailable) {
            _uiState.value = state.copy(errorMessage = "Configura Supabase e Google OAuth prima di usarlo.")
            return
        }
        viewModelScope.launch {
            _uiState.value = state.copy(isLoading = true, errorMessage = null)
            try {
                signInWithGoogle.invoke()
                _uiState.value = currentState().copy(
                    isLoading = false,
                    successMessage = "Completa l'accesso nel browser.",
                )
            } catch (error: Exception) {
                _uiState.value = currentState().copy(
                    isLoading = false,
                    errorMessage = error.message ?: "Errore durante l'accesso con Google.",
                )
            }
        }
    }

    fun signInWithGoogleIdToken(idToken: String) {
        val state = currentState()
        if (state.isLoading) return

        if (!state.isRemoteAuthAvailable) {
            _uiState.value = state.copy(errorMessage = "Configura Supabase prima di usare Google.")
            return
        }
        submit {
            signInWithGoogleIdToken.invoke(idToken = idToken)
        }
    }

    fun onNavigationHandled() {
        _uiState.value = currentState().copy(
            isAuthenticated = false,
            requiresProfileCompletion = false,
        )
    }

    private fun submit(block: suspend () -> Unit) {
        viewModelScope.launch {
            _uiState.value = currentState().copy(isLoading = true, errorMessage = null)
            try {
                block()
                val profile = getCurrentUser()
                _uiState.value = currentState().copy(
                    isLoading = false,
                    isAuthenticated = profile?.isComplete == true,
                    requiresProfileCompletion = profile?.isComplete != true,
                )
            } catch (error: Exception) {
                Log.e(TAG, "Authentication failed", error)
                _uiState.value = currentState().copy(
                    isLoading = false,
                    errorMessage = error.message ?: "Errore durante l'autenticazione.",
                )
            }
        }
    }

    private fun currentState(): AuthUiState =
        _uiState.value ?: AuthUiState(isRemoteAuthAvailable = isRemoteAuthAvailable())

    private companion object {
        const val TAG = "AuthViewModel"
    }
}
