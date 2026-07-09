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
 * ViewModel dei flussi login e registrazione.
 *
 * Centralizza validazione UI minima, invocazione dei use case auth e decisione di
 * navigazione post-login. I Fragment restano responsabili solo di binding, launcher
 * Android e rendering dello stato.
 *
 * @param getCurrentUser recupera il profilo associato alla sessione corrente
 * @param isRemoteAuthAvailable indica se la build può usare auth remota
 * @param hasRemoteSession verifica se esiste una sessione remota valida
 * @param signIn use case di login email/password
 * @param signUp use case di registrazione email/password
 * @param signInWithGoogle use case per flusso Google gestito dal repository
 * @param signInWithGoogleIdToken use case per login Google tramite token nativo
 * @sideEffects aggiorna `uiState` e può avviare richieste auth tramite use case
 * @threadSafety le mutazioni di stato avvengono nel `viewModelScope`; usare dal main thread UI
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

    /**
     * Aggiorna l'email del form e rimuove eventuali errori precedenti.
     *
     * @param email valore corrente del campo email
     * @sideEffects aggiorna `uiState`
     * @threadSafety usare dal main thread UI
     */
    fun onEmailChanged(email: String) {
        _uiState.value = currentState().copy(email = email, errorMessage = null)
    }

    /**
     * Aggiorna la password del form e rimuove eventuali errori precedenti.
     *
     * @param password valore corrente del campo password
     * @sideEffects aggiorna `uiState`
     * @threadSafety usare dal main thread UI
     */
    fun onPasswordChanged(password: String) {
        _uiState.value = currentState().copy(password = password, errorMessage = null)
    }

    /**
     * Aggiorna la conferma password usata dalla registrazione.
     *
     * @param confirmPassword valore corrente del campo conferma password
     * @sideEffects aggiorna `uiState`
     * @threadSafety usare dal main thread UI
     */
    fun onConfirmPasswordChanged(confirmPassword: String) {
        _uiState.value = currentState().copy(confirmPassword = confirmPassword, errorMessage = null)
    }

    /**
     * Aggiorna lo username opzionale del form registrazione.
     *
     * @param username valore corrente del campo username
     * @sideEffects aggiorna `uiState`
     * @threadSafety usare dal main thread UI
     */
    fun onUsernameChanged(username: String) {
        _uiState.value = currentState().copy(username = username, errorMessage = null)
    }

    /**
     * Avvia il login email/password.
     *
     * Se l'auth remota non è configurata, espone un errore UI senza chiamare il dominio.
     *
     * @sideEffects aggiorna `uiState` e può creare una sessione remota tramite use case
     * @threadSafety ignora la concorrenza solo tramite stato UI; il repository gestisce la richiesta effettiva
     */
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

    /**
     * Avvia la registrazione email/password.
     *
     * Il controllo password/conferma resta qui perché riguarda il form di registrazione,
     * mentre le regole auth minime restano nei use case.
     *
     * @sideEffects aggiorna `uiState` e può creare account/sessione tramite use case
     * @threadSafety ignora la concorrenza solo tramite stato UI; il repository gestisce la richiesta effettiva
     */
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

    /**
     * Avvia il login Google gestito dal repository.
     *
     * Questo percorso è mantenuto per provider che gestiscono internamente l'apertura del
     * browser o del flusso federato. Il login nativo con Credential Manager usa invece
     * `signInWithGoogleIdToken`.
     *
     * @sideEffects aggiorna `uiState` e può avviare il flusso Google remoto
     * @threadSafety evita invii multipli quando `isLoading` è già attivo
     */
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

    /**
     * Completa il login Google usando un ID token ottenuto dalla UI Android.
     *
     * @param idToken token rilasciato da Credential Manager/Google provider
     * @sideEffects aggiorna `uiState` e può creare una sessione remota tramite use case
     * @threadSafety evita invii multipli quando `isLoading` è già attivo
     */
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

    /**
     * Consuma i flag di navigazione post-auth.
     *
     * I flag sono nello stato perché osservati dal Fragment; devono essere azzerati dopo
     * la navigazione per evitare nuove navigazioni dopo ricreazioni della view.
     *
     * @sideEffects aggiorna `uiState`
     * @threadSafety usare dal main thread UI
     */
    fun onNavigationHandled() {
        _uiState.value = currentState().copy(
            isAuthenticated = false,
            requiresProfileCompletion = false,
        )
    }

    /**
     * Esegue un'operazione auth e traduce l'esito in stato UI.
     *
     * Dopo un auth riuscito rilegge il profilo: se è completo manda alla mappa, altrimenti
     * al completamento profilo.
     */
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
        /** Tag stabile per filtrare gli errori del flusso auth nei log. */
        const val TAG = "AuthViewModel"
    }
}
