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
 * ViewModel della schermata di completamento profilo.
 *
 * Mantiene il form profilo, delega validazione e salvataggio ai use case e converte gli
 * errori tipizzati del dominio in messaggi leggibili dalla UI.
 *
 * @param getCurrentUser use case per precaricare il profilo corrente
 * @param completeUserProfile use case che valida unicità username e salva il profilo
 * @sideEffects aggiorna `uiState` e può salvare il profilo tramite use case
 * @threadSafety le mutazioni di stato avvengono nel `viewModelScope`; usare dal main thread UI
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

    /**
     * Aggiorna lo username nel form profilo.
     *
     * @param username valore corrente del campo username
     * @sideEffects aggiorna `uiState`
     * @threadSafety usare dal main thread UI
     */
    fun onUsernameChanged(username: String) {
        _uiState.value = currentState().copy(username = username, errorMessage = null)
    }

    /**
     * Aggiorna il nome completo nel form profilo.
     *
     * @param fullName valore corrente del campo nome completo
     * @sideEffects aggiorna `uiState`
     * @threadSafety usare dal main thread UI
     */
    fun onFullNameChanged(fullName: String) {
        _uiState.value = currentState().copy(fullName = fullName, errorMessage = null)
    }

    /**
     * Aggiorna la data di nascita selezionata.
     *
     * @param birthDate data in formato ISO usata dal dominio
     * @sideEffects aggiorna `uiState`
     * @threadSafety usare dal main thread UI
     */
    fun onBirthDateChanged(birthDate: String) {
        _uiState.value = currentState().copy(birthDate = birthDate, errorMessage = null)
    }

    /**
     * Aggiorna l'avatar selezionato/scattato per il profilo.
     *
     * @param avatarUri URI dell'immagine prodotta dal flusso fotocamera
     * @sideEffects aggiorna `uiState`
     * @threadSafety usare dal main thread UI
     */
    fun onAvatarSelected(avatarUri: String) {
        _uiState.value = currentState().copy(avatarUri = avatarUri, errorMessage = null)
    }

    /**
     * Valida e salva i dati correnti del profilo.
     *
     * Il ViewModel non duplica le regole: interpreta solo il risultato del use case e
     * produce stato UI o messaggi localizzati.
     *
     * @sideEffects può salvare il profilo tramite use case e aggiornare `uiState`
     * @threadSafety evita stato condiviso esterno tranne `currentProfile`, aggiornato nel main flow UI
     */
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

    /**
     * Consuma l'evento di navigazione dopo completamento profilo.
     *
     * @sideEffects aggiorna `uiState`
     * @threadSafety usare dal main thread UI
     */
    fun onNavigationHandled() {
        _uiState.value = currentState().copy(isCompleted = false)
    }

    /**
     * Traduce errori di dominio in messaggi mostrabili nella schermata.
     *
     * Manteniamo la traduzione qui perché il dominio non deve dipendere da stringhe UI.
     */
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

    /**
     * Normalizza gli errori di salvataggio non tipizzati.
     *
     * Alcuni backend espongono conflitti username come errori generici: questa mappatura
     * evita di mostrare messaggi tecnici all'utente.
     */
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
