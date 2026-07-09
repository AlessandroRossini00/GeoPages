package it.unipi.a.rossini6.geopages.ui.auth

/**
 * Stato condiviso dalle schermate di login e registrazione.
 *
 * Il ViewModel mantiene in un solo oggetto i campi del form, la disponibilità della
 * configurazione remota e i flag di navigazione post-auth. I Fragment devono limitarsi
 * a renderizzare questo stato e a notificare le interazioni utente.
 *
 * @property isLoading indica che una richiesta auth è in corso e i comandi UI vanno disabilitati
 * @property isRemoteAuthAvailable segnala se la build può usare il provider auth remoto
 * @property email email inserita nel form corrente
 * @property password password inserita nel form corrente
 * @property confirmPassword conferma password usata solo dalla registrazione
 * @property username username opzionale usato dal flusso di registrazione
 * @property errorMessage messaggio transitorio da mostrare all'utente
 * @property successMessage messaggio transitorio per operazioni avviate correttamente
 * @property isAuthenticated evento di navigazione verso l'area principale
 * @property requiresProfileCompletion evento di navigazione verso il completamento profilo
 * @sideEffects nessuno; stato immutabile
 * @threadSafety sicuro da condividere perché immutabile
 */
data class AuthUiState(
    val isLoading: Boolean = false,
    val isRemoteAuthAvailable: Boolean = false,
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val username: String = "",
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val isAuthenticated: Boolean = false,
    val requiresProfileCompletion: Boolean = false,
)
