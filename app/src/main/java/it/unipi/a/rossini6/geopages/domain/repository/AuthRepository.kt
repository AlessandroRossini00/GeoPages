package it.unipi.a.rossini6.geopages.domain.repository

/**
 * Contratto di dominio per l'autenticazione dell'utente.
 *
 * L'interfaccia nasconde se l'app sta usando autenticazione locale, Supabase o un
 * provider federato. I use case dipendono da questo contratto per mantenere la UI
 * indipendente dagli SDK di autenticazione e dalla persistenza della sessione.
 *
 * @sideEffects dipendono dall'implementazione: possono creare sessioni remote, leggere
 * token persistiti o cancellare credenziali locali
 * @threadSafety le implementazioni devono essere sicure per chiamate da coroutine diverse
 * oppure delegare la sincronizzazione al provider auth sottostante
 */
interface AuthRepository {
    /**
     * Indica se la build corrente dispone di un provider auth remoto configurato.
     *
     * Il dominio usa questo flag per distinguere i flussi che richiedono una sessione
     * remota da quelli locali, senza conoscere `BuildConfig` o il client Supabase.
     */
    val isRemoteAuthAvailable: Boolean

    /**
     * Verifica se esiste una sessione remota utilizzabile.
     *
     * La funzione deve considerare anche eventuali sessioni ripristinabili dallo storage
     * del provider auth, non solo lo stato già caricato in memoria.
     *
     * @return `true` se una sessione remota valida è disponibile
     * @throws Throwable se il provider auth o lo storage della sessione falliscono
     * @sideEffects può leggere o ripristinare token persistiti
     * @threadSafety demandata all'implementazione concreta del provider auth
     */
    suspend fun hasRemoteSession(): Boolean

    /**
     * Autentica l'utente tramite email e password.
     *
     * Le credenziali vengono passate solo al repository: la UI non deve conservarle dopo
     * la richiesta e il dominio non espone dettagli del token risultante.
     *
     * @param email email inserita dall'utente
     * @param password password inserita dall'utente
     * @throws Throwable se autenticazione, rete o persistenza della sessione falliscono
     * @sideEffects può creare una sessione auth e salvarla nello storage del provider
     * @threadSafety demandata all'implementazione concreta del provider auth
     */
    suspend fun signIn(email: String, password: String)

    /**
     * Registra un nuovo utente tramite email, password e username pubblico.
     *
     * L'implementazione deve mantenere coerenti account auth e profilo applicativo:
     * se il provider remoto crea una sessione, il profilo deve poter essere recuperato
     * dai repository di profilo.
     *
     * @param email email usata per creare l'account
     * @param password password dell'account; non deve essere conservata dai chiamanti
     * @param username username pubblico associato al profilo applicativo
     * @throws Throwable se registrazione, rete o salvataggio profilo falliscono
     * @sideEffects può creare account remoto, sessione auth e profilo applicativo
     * @threadSafety demandata all'implementazione concreta del provider auth
     */
    suspend fun signUp(email: String, password: String, username: String)

    /**
     * Avvia il flusso di accesso Google gestito dal repository.
     *
     * Questo metodo esiste per implementazioni che incapsulano completamente il flusso
     * federato. Le UI che ricevono già un token dovrebbero usare `signInWithGoogleIdToken`.
     *
     * @throws Throwable se il provider Google o il provider auth remoto falliscono
     * @sideEffects può aprire o completare un flusso di autenticazione federata
     * @threadSafety demandata all'implementazione concreta
     */
    suspend fun signInWithGoogle()

    /**
     * Autentica l'utente remoto usando un ID token Google già ottenuto dalla UI.
     *
     * Il repository traduce il token federato in una sessione applicativa senza esporre
     * alla UI i dettagli del provider remoto.
     *
     * @param idToken token Google ricevuto dal provider Android
     * @throws Throwable se il token è rifiutato o la sessione remota non può essere creata
     * @sideEffects può creare o aggiornare la sessione auth persistita
     * @threadSafety demandata all'implementazione concreta del provider auth
     */
    suspend fun signInWithGoogleIdToken(idToken: String)

    /**
     * Termina la sessione dell'utente corrente.
     *
     * L'implementazione deve rimuovere lo stato auth rilevante per evitare che i use case
     * successivi continuino a operare come utente precedente.
     *
     * @throws Throwable se il provider remoto o la pulizia locale falliscono
     * @sideEffects invalida la sessione corrente e può cancellare token persistiti
     * @threadSafety demandata all'implementazione concreta del provider auth
     */
    suspend fun signOut()
}
