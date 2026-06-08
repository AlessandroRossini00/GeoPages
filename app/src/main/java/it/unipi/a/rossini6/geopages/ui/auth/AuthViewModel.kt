package it.unipi.a.rossini6.geopages.ui.auth

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.unipi.a.rossini6.geopages.core.utils.IdGenerator
import it.unipi.a.rossini6.geopages.domain.model.UserProfile
import it.unipi.a.rossini6.geopages.domain.usecase.auth.CreateLocalUserUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.GetCurrentUserUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.HasRemoteSessionUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.IsRemoteAuthAvailableUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.SignInUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.SignInWithGoogleUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.SignUpUseCase
import kotlinx.coroutines.launch

class AuthViewModel(
    private val getCurrentUser: GetCurrentUserUseCase,
    private val createLocalUser: CreateLocalUserUseCase,
    private val isRemoteAuthAvailable: IsRemoteAuthAvailableUseCase,
    private val hasRemoteSession: HasRemoteSessionUseCase,
    private val signIn: SignInUseCase,
    private val signUp: SignUpUseCase,
    private val signInWithGoogle: SignInWithGoogleUseCase,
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

    fun continueOffline() {
        viewModelScope.launch {
            val existingUser = getCurrentUser()
            if (existingUser == null) {
                createLocalUser(
                    UserProfile(
                        id = IdGenerator.generateId(),
                        username = "Utente locale",
                        fullName = null,
                        birthDate = null,
                        avatarUri = null,
                        createdAt = System.currentTimeMillis(),
                    ),
                )
            }
            val profile = getCurrentUser()
            _uiState.value = currentState().copy(
                isAuthenticated = profile?.isComplete == true,
                requiresProfileCompletion = profile?.isComplete != true,
            )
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
                _uiState.value = currentState().copy(
                    isLoading = false,
                    errorMessage = error.message ?: "Errore durante l'autenticazione.",
                )
            }
        }
    }

    private fun currentState(): AuthUiState =
        _uiState.value ?: AuthUiState(isRemoteAuthAvailable = isRemoteAuthAvailable())
}
