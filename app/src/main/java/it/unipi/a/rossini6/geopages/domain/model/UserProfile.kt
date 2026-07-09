package it.unipi.a.rossini6.geopages.domain.model

/**
 * Profilo applicativo dell'utente.
 *
 * Il profilo è distinto dalla sessione di autenticazione: può essere creato o
 * completato indipendentemente dal provider auth, così l'app mantiene un modello
 * coerente sia in modalità locale sia in modalità remota.
 *
 * @property id identificativo stabile dell'utente nel dominio applicativo
 * @property username nome pubblico usato per riconoscere l'utente nell'app
 * @property fullName nome completo richiesto per considerare completo il profilo
 * @property birthDate data di nascita richiesta per completare il profilo
 * @property avatarUri avatar obbligatorio per il profilo completo
 * @property createdAt timestamp di creazione del profilo
 * @sideEffects nessuno; modello immutabile
 * @threadSafety sicuro da condividere tra coroutine perché immutabile
 */
data class UserProfile(
    val id: String,
    val username: String,
    val fullName: String?,
    val birthDate: String?,
    val avatarUri: String?,
    val createdAt: Long,
) {
    /**
     * Indica se il profilo contiene tutti i dati richiesti dal flusso di onboarding.
     *
     * La proprietà resta nel modello di dominio perché rappresenta una regola stabile
     * dell'app, non una scelta di presentazione della UI.
     */
    val isComplete: Boolean
        get() = username.isNotBlank() &&
            !fullName.isNullOrBlank() &&
            !birthDate.isNullOrBlank() &&
            !avatarUri.isNullOrBlank()
}
