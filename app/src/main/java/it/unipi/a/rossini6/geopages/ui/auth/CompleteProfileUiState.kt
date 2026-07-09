package it.unipi.a.rossini6.geopages.ui.auth

/**
 * Stato della schermata di completamento profilo.
 *
 * I campi rappresentano il contenuto del form e l'esito del salvataggio. `isCompleted`
 * viene trattato dal Fragment come evento di navigazione e deve essere azzerato dopo
 * l'uso per evitare navigazioni ripetute dopo ricreazioni della view.
 *
 * @property isLoading indica caricamento iniziale o salvataggio in corso
 * @property username username pubblico visualizzato nel form
 * @property fullName nome completo visualizzato nel form
 * @property birthDate data di nascita nel formato richiesto dal dominio
 * @property avatarUri URI dell'avatar scattato tramite fotocamera interna
 * @property errorMessage messaggio transitorio da mostrare all'utente
 * @property isCompleted evento di navigazione verso l'area principale dopo salvataggio riuscito
 * @sideEffects nessuno; stato immutabile
 * @threadSafety sicuro da condividere perché immutabile
 */
data class CompleteProfileUiState(
    val isLoading: Boolean = true,
    val username: String = "",
    val fullName: String = "",
    val birthDate: String = "",
    val avatarUri: String? = null,
    val errorMessage: String? = null,
    val isCompleted: Boolean = false,
)
