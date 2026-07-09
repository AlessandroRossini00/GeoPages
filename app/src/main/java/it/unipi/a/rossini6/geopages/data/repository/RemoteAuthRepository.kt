package it.unipi.a.rossini6.geopages.data.repository

import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabaseAuthService
import it.unipi.a.rossini6.geopages.domain.model.UserProfile
import it.unipi.a.rossini6.geopages.domain.repository.AuthRepository
import it.unipi.a.rossini6.geopages.domain.repository.ProfileRepository

/**
 * Repository di autenticazione basato su Supabase.
 *
 * Traduce i flussi Auth remoti nel contratto del dominio e si assicura che dopo un
 * login riuscito esista sempre un profilo applicativo salvato tramite `ProfileRepository`.
 *
 * @param authService servizio Supabase che gestisce sessione e provider Auth
 * @param profileRepository repository profili usato per creare o recuperare il profilo
 * applicativo dopo il login
 * @sideEffects può modificare la sessione Supabase e salvare profili tramite `ProfileRepository`
 * @threadSafety non mantiene stato mutabile proprio; la concorrenza è delegata ai servizi sottostanti
 */
class RemoteAuthRepository(
    private val authService: SupabaseAuthService,
    private val profileRepository: ProfileRepository,
) : AuthRepository {
    /**
     * Indica ai use case che questa implementazione può parlare con un provider remoto.
     */
    override val isRemoteAuthAvailable: Boolean = true

    /**
     * Verifica se esiste una sessione remota ancora valida.
     *
     * La validazione passa dal servizio Supabase, che distingue tra rete assente e
     * sessione realmente invalida.
     *
     * @return `true` se Supabase o la sessione locale validabile riconoscono l'utente
     * @sideEffects può ricaricare o pulire la sessione Supabase
     * @threadSafety sicura se invocata da coroutine
     */
    override suspend fun hasRemoteSession(): Boolean =
        authService.validatedCurrentUser() != null

    /**
     * Effettua login email/password e garantisce la presenza del profilo applicativo.
     *
     * Auth e profilo sono separati: dopo l'autenticazione, il repository recupera o crea
     * il profilo necessario al resto dell'app.
     *
     * @param email email dell'account Supabase
     * @param password password dell'account; non viene persistita dal repository
     * @throws IllegalStateException se Supabase non restituisce un utente valido
     * @sideEffects aggiorna la sessione Supabase e può salvare il profilo locale/remoto
     * @threadSafety sicura se invocata da coroutine
     */
    override suspend fun signIn(email: String, password: String) {
        val remoteUser = authService.signIn(email = email, password = password)
            ?: throw IllegalStateException("Credenziali non valide.")
        profileRepository.getCurrentUser()
            ?: profileRepository.saveProfile(remoteUser.toUserProfile())
    }

    /**
     * Registra un nuovo account e salva il profilo pubblico iniziale.
     *
     * Lo username arriva dal flusso applicativo, non da Supabase Auth: viene quindi
     * applicato come override quando si costruisce il profilo dominio.
     *
     * @param email email del nuovo account
     * @param password password scelta dall'utente; non viene persistita dal repository
     * @param username username pubblico validato dai livelli superiori
     * @throws IllegalStateException se Supabase richiede conferma email o non crea sessione immediata
     * @sideEffects crea una sessione Supabase e salva il profilo applicativo
     * @threadSafety sicura se invocata da coroutine
     */
    override suspend fun signUp(email: String, password: String, username: String) {
        val remoteUser = authService.signUp(email = email, password = password)
            ?: throw IllegalStateException("Registrazione avviata. Controlla la tua email se la conferma e attiva.")
        remoteUser.toUserProfile(usernameOverride = username).also { profile ->
            profileRepository.saveProfile(profile)
        }
    }

    /**
     * Avvia il flusso OAuth Google.
     *
     * Il completamento del redirect viene gestito dal client Supabase; qui il repository
     * espone solo l'azione richiesta dal dominio.
     *
     * @sideEffects può aprire il provider OAuth e aggiornare la sessione Supabase
     * @threadSafety sicura se invocata da coroutine
     */
    override suspend fun signInWithGoogle() {
        authService.signInWithGoogle()
    }

    /**
     * Completa il login Google tramite ID token e garantisce il profilo applicativo.
     *
     * @param idToken token Google ricevuto dal provider nativo
     * @throws IllegalStateException se Supabase non completa l'accesso
     * @sideEffects aggiorna la sessione Supabase e può salvare il profilo applicativo
     * @threadSafety sicura se invocata da coroutine
     */
    override suspend fun signInWithGoogleIdToken(idToken: String) {
        val remoteUser = authService.signInWithGoogleIdToken(idToken = idToken)
            ?: throw IllegalStateException("Accesso Google non completato.")
        profileRepository.getCurrentUser()
            ?: profileRepository.saveProfile(remoteUser.toUserProfile())
    }

    /**
     * Chiude la sessione remota corrente.
     *
     * La gestione dei dati locali resta fuori da questo metodo: mantenerli o pulirli è
     * una scelta del flusso offline-first, non del provider Auth.
     *
     * @sideEffects invalida la sessione Supabase
     * @threadSafety sicura se invocata da coroutine
     */
    override suspend fun signOut() {
        authService.signOut()
    }

    /**
     * Costruisce il profilo applicativo minimo a partire dall'utente Supabase Auth.
     *
     * Supabase Auth identifica l'utente, ma non contiene necessariamente tutti i campi
     * pubblici richiesti dall'app. Lo username esplicito della registrazione ha priorità;
     * in assenza di override viene usata l'email come fallback leggibile.
     *
     * @receiver utente restituito dal client Supabase Auth
     * @param usernameOverride username scelto nel flusso di registrazione, se disponibile
     * @return profilo dominio pronto per essere salvato dal repository profili
     * @sideEffects nessuno
     * @threadSafety pura; non legge né modifica stato condiviso
     */
    private fun io.github.jan.supabase.auth.user.UserInfo.toUserProfile(
        usernameOverride: String? = null,
    ): UserProfile =
        UserProfile(
            id = id,
            username = usernameOverride
                ?.takeIf { it.isNotBlank() }
                ?: email
                ?: "Utente",
            fullName = null,
            birthDate = null,
            avatarUri = null,
            createdAt = System.currentTimeMillis(),
        )
}
