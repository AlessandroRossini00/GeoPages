package it.unipi.a.rossini6.geopages.ui.auth

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.unipi.a.rossini6.geopages.domain.model.UserProfile
import it.unipi.a.rossini6.geopages.domain.usecase.auth.CompleteUserProfileResult
import it.unipi.a.rossini6.geopages.domain.usecase.auth.CompleteUserProfileUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.GetCurrentUserUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.ProfileValidationError
import kotlinx.coroutines.launch
/**
 * ViewModel che gestisce il flusso UI di autenticazione e completamento profilo.
 * Prepara UiState/UiEvent e mantiene la logica fuori dal Fragment.
 */
class CompleteProfileViewModel(
    private val getCurrentUser: GetCurrentUserUseCase,
    private val completeUserProfile: CompleteUserProfileUseCase,
) : ViewModel() {
    private var currentProfile: UserProfile? = null

    private val _uiState = MutableLiveData(CompleteProfileUiState())
    val uiState: LiveData<CompleteProfileUiState> = _uiState

    init {
        viewModelScope.launch {
            currentProfile = getCurrentUser()
            val profile = currentProfile
            _uiState.value = CompleteProfileUiState(
                isLoading = false,
                username = profile
                    ?.takeIf { it.isComplete }
                    ?.username
                    .orEmpty(),
                fullName = profile?.fullName.orEmpty(),
                birthDate = profile?.birthDate.orEmpty(),
                avatarUri = profile?.avatarUri,
            )
        }
    }

    fun onUsernameChanged(username: String) {
        _uiState.value = currentState().copy(username = username, errorMessage = null)
    }

    fun onFullNameChanged(fullName: String) {
        _uiState.value = currentState().copy(fullName = fullName, errorMessage = null)
    }

    fun onBirthDateChanged(birthDate: String) {
        _uiState.value = currentState().copy(birthDate = birthDate, errorMessage = null)
    }

    fun onAvatarSelected(avatarUri: String) {
        _uiState.value = currentState().copy(avatarUri = avatarUri, errorMessage = null)
    }

    fun save() {
        val state = currentState()
        viewModelScope.launch {
            _uiState.value = state.copy(isLoading = true, errorMessage = null)
            try {
                when (
                    val result = completeUserProfile(
                        currentProfile = currentProfile,
                        username = state.username,
                        fullName = state.fullName,
                        birthDate = state.birthDate,
                        avatarUri = state.avatarUri,
                    )
                ) {
                    is CompleteUserProfileResult.Success -> {
                        currentProfile = result.userProfile
                        _uiState.value = currentState().copy(
                            isLoading = false,
                            isCompleted = true,
                        )
                    }

                    is CompleteUserProfileResult.ValidationError -> {
                        _uiState.value = currentState().copy(
                            isLoading = false,
                            errorMessage = validationErrorMessage(result.error),
                        )
                    }

                    CompleteUserProfileResult.UsernameAlreadyUsed -> {
                        _uiState.value = currentState().copy(
                            isLoading = false,
                            errorMessage = "Username gia in uso.",
                        )
                    }
                }
            } catch (error: Exception) {
                _uiState.value = currentState().copy(
                    isLoading = false,
                    errorMessage = saveErrorMessage(error),
                )
            }
        }
    }

    fun onNavigationHandled() {
        _uiState.value = currentState().copy(isCompleted = false)
    }

    private fun validationErrorMessage(error: ProfileValidationError): String =
        when (error) {
            ProfileValidationError.USERNAME_EMPTY -> "Inserisci uno username."
            ProfileValidationError.USERNAME_TOO_SHORT -> "Lo username deve avere almeno 3 caratteri."
            ProfileValidationError.USERNAME_TOO_LONG -> "Lo username puo avere massimo 20 caratteri."
            ProfileValidationError.USERNAME_INVALID_CHARACTERS -> "Usa solo lettere, numeri e underscore nello username."
            ProfileValidationError.FULL_NAME_EMPTY -> "Inserisci il nome."
            ProfileValidationError.FULL_NAME_TOO_SHORT -> "Il nome deve avere almeno 2 caratteri."
            ProfileValidationError.FULL_NAME_TOO_LONG -> "Il nome puo avere massimo 60 caratteri."
            ProfileValidationError.BIRTH_DATE_EMPTY -> "Inserisci la data di nascita."
            ProfileValidationError.BIRTH_DATE_INVALID -> "Inserisci una data di nascita valida."
            ProfileValidationError.AVATAR_EMPTY -> "Aggiungi una foto profilo."
        }

    private fun saveErrorMessage(error: Exception): String {
        val message = error.message.orEmpty()
        return if (
            message.contains("username", ignoreCase = true) ||
            message.contains("unique", ignoreCase = true) ||
            message.contains("duplicate", ignoreCase = true)
        ) {
            "Username gia in uso."
        } else {
            message.ifBlank { "Errore durante il salvataggio del profilo." }
        }
    }

    private fun currentState(): CompleteProfileUiState =
        _uiState.value ?: CompleteProfileUiState()
}
