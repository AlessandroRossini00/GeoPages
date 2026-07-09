package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.domain.repository.AuthRepository

/**
 * Coordina la registrazione tramite email e password.
 *
 * La validazione minima resta nel dominio per mantenere coerente il comportamento tra
 * schermate diverse. Lo username vuoto viene derivato dall'email per garantire un profilo
 * iniziale utilizzabile anche quando la UI non richiede ancora tutti i dati profilo.
 *
 * @param authRepository contratto di autenticazione usato senza esporre SDK o storage sessione
 * @sideEffects nessuno direttamente; delega al repository creazione account, sessione e profilo
 * @threadSafety stateless; sicuro da condividere tra ViewModel/coroutine
 */
class SignUpUseCase(
    private val authRepository: AuthRepository,
) {
    /**
     * Registra un utente dopo aver validato email e lunghezza minima della password.
     *
     * @param email email usata per creare l'account; viene normalizzata rimuovendo spazi esterni
     * @param password password dell'account; non viene modificata per preservarne il valore esatto
     * @param username username pubblico opzionale; se vuoto viene derivato dalla parte locale dell'email
     * @throws IllegalArgumentException se email è vuota o password troppo corta
     * @throws Throwable se il repository non riesce a completare registrazione o salvataggio profilo
     * @sideEffects può creare account, sessione e profilo tramite il repository
     * @threadSafety stateless; sicuro da richiamare da coroutine diverse
     */
    suspend operator fun invoke(email: String, password: String, username: String) {
        require(email.isNotBlank()) {
            "Inserisci un'email valida."
        }
        require(password.length >= MIN_PASSWORD_LENGTH) {
            "La password deve contenere almeno $MIN_PASSWORD_LENGTH caratteri."
        }
        val cleanUsername = username.trim().ifBlank { email.substringBefore("@") }
        authRepository.signUp(
            email = email.trim(),
            password = password,
            username = cleanUsername,
        )
    }

    private companion object {
        /**
         * Lunghezza minima applicata prima di delegare la registrazione al provider auth.
         *
         * Mantenerla nel use case evita che schermate diverse applichino soglie incoerenti.
         */
        const val MIN_PASSWORD_LENGTH = 6
    }
}
