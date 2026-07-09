package it.unipi.a.rossini6.geopages.data.remote.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.OAuthProvider
import io.github.jan.supabase.auth.providers.invoke
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.providers.builtin.IDToken
import io.github.jan.supabase.auth.user.UserInfo
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.postgrest.from
import it.unipi.a.rossini6.geopages.data.remote.dto.UserProfileDto
import io.ktor.client.plugins.HttpRequestTimeoutException
import java.util.Locale

/**
 * Servizio remoto per autenticazione e profili Supabase.
 *
 * Questo servizio incapsula il client Supabase e mantiene fuori da repository e UI i
 * dettagli dei provider Auth, del deep link OAuth e della tabella remota `profiles`.
 * La validazione della sessione distingue esplicitamente tra rete non disponibile e
 * sessione rifiutata dal server: offline non equivale a logout, mentre una sessione
 * respinta dal remoto non deve restare utilizzabile.
 *
 * @param client client Supabase condiviso, già configurato con Auth, PostgREST e storage
 * di sessione persistente
 * @sideEffects nessuno a livello di istanza; le funzioni di autenticazione modificano la
 * sessione Supabase e le funzioni profilo modificano o leggono la tabella remota `profiles`
 * @threadSafety non mantiene stato mutabile proprio; la concorrenza sulla sessione Auth è
 * gestita dal client Supabase condiviso
 */
class SupabaseAuthService(
    private val client: SupabaseClient,
) {
    /**
     * Restituisce l'utente presente nella sessione locale del client Supabase.
     *
     * Non effettua chiamate di rete e non garantisce che il server accetti ancora la
     * sessione. Usarla solo quando serve leggere lo stato locale già caricato; per una
     * decisione di accesso usare `validatedCurrentUser()`.
     *
     * @return utente attualmente caricato nella sessione locale del client, oppure `null`
     * se non esiste una sessione in memoria
     * @sideEffects nessuno
     * @threadSafety sicura per letture concorrenti; non modifica la sessione
     */
    fun currentUser(): UserInfo? =
        client.auth.currentUserOrNull()

    /**
     * Valida la sessione corrente contro Supabase quando la rete lo consente.
     *
     * La funzione ricarica prima l'eventuale sessione persistita dal client e poi tenta
     * una validazione remota. Se il problema è solo connettività, ritorna l'utente locale
     * per non bloccare il flusso offline-first; se il server rifiuta la sessione, la
     * cancella per evitare che l'app continui con credenziali non più valide.
     *
     * @return utente confermato dal server, utente locale quando la rete è temporaneamente
     * indisponibile, oppure `null` se la sessione è assente o viene considerata invalida
     * @throws io.github.jan.supabase.exceptions.SupabaseEncodingException se il client non
     * riesce a decodificare la sessione persistita
     * @sideEffects può ricaricare la sessione Supabase salvata, aggiornarla dopo la validazione
     * remota o cancellarla quando il server la rifiuta
     * @threadSafety sicura per l'uso da coroutine; chiamate concorrenti condividono lo stato
     * Auth gestito dal client Supabase
     */
    suspend fun validatedCurrentUser(): UserInfo? {
        prepareAuthSession()
        val localUser = currentUser() ?: return null
        return try {
            client.auth.retrieveUserForCurrentSession(updateSession = true)
        } catch (error: HttpRequestException) {
            // La perdita di rete non invalida l'identità locale: i repository possono
            // continuare a servire dati Room e rimandare la sincronizzazione.
            if (error.isNetworkUnavailable()) {
                return localUser
            }
            // Un rifiuto remoto è trattato come autoritativo: mantenere la sessione locale
            // produrrebbe uno stato di autenticazione non più confermato dal server.
            client.auth.clearSession()
            null
        } catch (_: HttpRequestTimeoutException) {
            // Un timeout non dimostra che la sessione sia invalida. Lo trattiamo come
            // indisponibilità temporanea per non forzare logout durante rete instabile.
            localUser
        } catch (_: Exception) {
            // Errori non classificati durante la validazione possono lasciare lo stato Auth
            // ambiguo. In quel caso è più sicuro richiedere una nuova autenticazione.
            client.auth.clearSession()
            null
        }
    }

    /**
     * Effettua login email/password tramite Supabase Auth.
     *
     * Il servizio inoltra le credenziali al provider e non conserva la password. Validazione
     * di formato, messaggi utente e creazione del profilo applicativo restano fuori da
     * questo metodo per mantenere separati Auth remoto e dominio dell'app.
     *
     * @param email indirizzo email dell'account Supabase da autenticare
     * @param password password dell'account Supabase; viene inoltrata al provider Auth e non
     * deve essere salvata dall'app
     * @return utente autenticato caricato nella sessione corrente, oppure `null` se il client
     * Supabase non espone ancora l'utente dopo il login
     * @throws io.github.jan.supabase.exceptions.HttpRequestException se Supabase rifiuta le
     * credenziali, la richiesta HTTP fallisce o la rete non è disponibile
     * @sideEffects crea o aggiorna la sessione persistita dal client Supabase
     * @threadSafety sicura per l'uso da coroutine; chiamate concorrenti di login condividono
     * la stessa sessione Auth del client
     */
    suspend fun signIn(email: String, password: String): UserInfo? {
        client.auth.signInWith(Email) {
            this.email = email
            this.password = password
        }
        return currentUser()
    }

    /**
     * Registra un nuovo account email/password tramite Supabase Auth.
     *
     * Questo metodo crea solo l'identità Auth. Il profilo pubblico dell'app vive nella
     * tabella `profiles` e viene creato o sincronizzato dal repository, perché può seguire
     * regole applicative diverse dal provider di autenticazione.
     *
     * @param email indirizzo email da registrare come nuova identità Supabase Auth
     * @param password password scelta dall'utente; viene inoltrata al provider Auth e non
     * deve essere salvata dall'app
     * @return utente caricato nella sessione corrente dopo la registrazione, oppure `null`
     * se il client Supabase non lo espone ancora
     * @throws io.github.jan.supabase.exceptions.HttpRequestException se Supabase rifiuta la
     * registrazione, la richiesta HTTP fallisce o la rete non è disponibile
     * @sideEffects crea un'identità Auth remota e può aggiornare la sessione persistita dal
     * client Supabase
     * @threadSafety sicura per l'uso da coroutine; chiamate concorrenti condividono la stessa
     * sessione Auth del client
     */
    suspend fun signUp(email: String, password: String): UserInfo? {
        client.auth.signUpWith(Email) {
            this.email = email
            this.password = password
        }
        return currentUser()
    }

    /**
     * Avvia il login OAuth Google usando il deep link registrato per l'app.
     *
     * La sessione viene preparata prima del redirect per evitare di iniziare un flusso
     * OAuth mentre il client Supabase non ha ancora ricaricato lo stato persistito. Il
     * parametro `prompt` forza la scelta account, utile quando sul dispositivo sono
     * presenti più identità Google.
     *
     * @throws io.github.jan.supabase.exceptions.HttpRequestException se Supabase o il provider
     * OAuth rifiutano la richiesta, oppure se la rete non è disponibile
     * @sideEffects apre un flusso OAuth esterno tramite Custom Tabs e può aggiornare la
     * sessione Supabase quando il callback viene completato
     * @threadSafety sicura per l'uso da coroutine; il risultato modifica la sessione Auth
     * condivisa del client
     */
    suspend fun signInWithGoogle() {
        prepareAuthSession()
        client.auth.signInWith(
            provider = OAuthProvider("google"),
            redirectUrl = SupabaseClientProvider.AUTH_DEEPLINK_URL,
        ) {
            queryParams["prompt"] = "select_account"
        }
    }

    /**
     * Completa il login Google tramite ID token già ottenuto dal provider nativo.
     *
     * Questo percorso è usato quando la UI riceve già un token Google valido dal provider
     * nativo. Supabase resta comunque l'autorità finale: il token viene scambiato con una
     * sessione gestita dal backend remoto.
     *
     * @param idToken token Google ottenuto dal provider nativo e da scambiare con una
     * sessione Supabase
     * @return utente autenticato nella sessione corrente, oppure `null` se il client Supabase
     * non lo espone ancora
     * @throws io.github.jan.supabase.exceptions.HttpRequestException se il token viene
     * rifiutato, lo scambio HTTP fallisce o la rete non è disponibile
     * @sideEffects crea o aggiorna la sessione Supabase persistita
     * @threadSafety sicura per l'uso da coroutine; il risultato modifica la sessione Auth
     * condivisa del client
     */
    suspend fun signInWithGoogleIdToken(idToken: String): UserInfo? {
        prepareAuthSession()
        client.auth.signInWith(IDToken) {
            this.idToken = idToken
            provider = Google
        }
        return currentUser()
    }

    /**
     * Chiude la sessione Supabase corrente.
     *
     * Il servizio invalida solo la sessione remota. La cache Room non viene toccata qui
     * perché la scelta di mantenere o rimuovere dati locali appartiene al repository e
     * al flusso offline-first.
     *
     * @throws io.github.jan.supabase.exceptions.HttpRequestException se Supabase rifiuta il
     * logout, la richiesta HTTP fallisce o la rete non è disponibile
     * @sideEffects invalida la sessione gestita dal client Supabase e può aggiornare lo
     * storage locale della sessione
     * @threadSafety sicura per l'uso da coroutine; il risultato modifica la sessione Auth
     * condivisa del client
     */
    suspend fun signOut() {
        client.auth.signOut()
    }

    /**
     * Inserisce o aggiorna il profilo applicativo nella tabella Supabase `profiles`.
     *
     * Auth e profilo applicativo sono due contratti diversi: Supabase Auth identifica
     * l'utente, mentre `profiles` contiene i dati pubblici usati dall'app. Tenerli separati
     * permette di aggiornare il profilo anche dopo il login o durante una sync successiva.
     *
     * @param profile DTO completo del profilo pubblico da inserire o aggiornare nella tabella
     * remota `profiles`
     * @throws io.github.jan.supabase.exceptions.SupabaseEncodingException se `profile` non
     * può essere serializzato nel payload atteso da Supabase
     * @throws io.github.jan.supabase.exceptions.HttpRequestException se PostgREST rifiuta
     * la scrittura, le policy RLS negano l'operazione o la richiesta non arriva al server
     * @sideEffects crea un nuovo profilo remoto o aggiorna quello esistente con lo stesso id
     * nella tabella `profiles`
     * @threadSafety sicura per profili diversi; sullo stesso profilo prevale l'ultima upsert
     * accettata da Supabase
     */
    suspend fun upsertProfile(profile: UserProfileDto) {
        client.from(TABLE_PROFILES).upsert(profile)
    }

    /**
     * Cerca un profilo remoto tramite username normalizzato.
     *
     * La normalizzazione in minuscolo centralizza il contratto case-insensitive dello
     * username, evitando che repository diversi applichino regole di ricerca divergenti.
     *
     * @param username username pubblico inserito dall'utente; viene normalizzato prima della query
     * @return profilo remoto associato allo username normalizzato, oppure `null` se non esiste
     * o non è visibile all'utente corrente
     * @throws io.github.jan.supabase.exceptions.SupabaseEncodingException se la risposta
     * remota non rispetta la forma attesa da `UserProfileDto`
     * @throws io.github.jan.supabase.exceptions.HttpRequestException se PostgREST rifiuta
     * la lettura, le policy RLS negano l'accesso o la richiesta non arriva al server
     * @sideEffects nessuno
     * @threadSafety sicura per chiamate concorrenti; legge uno snapshot remoto e non modifica
     * stato locale del servizio
     */
    suspend fun getProfileByUsername(username: String): UserProfileDto? =
        client.from(TABLE_PROFILES)
            .select {
                filter {
                    eq("username", username.trim().lowercase(Locale.US))
                }
            }
            .decodeSingleOrNull<UserProfileDto>()

    /**
     * Recupera un profilo remoto tramite id Supabase Auth.
     *
     * La tabella `profiles` usa lo stesso id della sessione Auth. Questa scelta evita un
     * mapping intermedio tra identità remota e profilo applicativo, semplificando lookup,
     * sincronizzazione e regole di ownership.
     *
     * @param id identificativo Supabase Auth usato anche come chiave primaria del profilo
     * applicativo
     * @return profilo remoto associato all'id Auth, oppure `null` se non esiste o non è
     * visibile all'utente corrente
     * @throws io.github.jan.supabase.exceptions.SupabaseEncodingException se la risposta
     * remota non rispetta la forma attesa da `UserProfileDto`
     * @throws io.github.jan.supabase.exceptions.HttpRequestException se PostgREST rifiuta
     * la lettura, le policy RLS negano l'accesso o la richiesta non arriva al server
     * @sideEffects nessuno
     * @threadSafety sicura per chiamate concorrenti; legge uno snapshot remoto e non modifica
     * stato locale del servizio
     */
    suspend fun getProfileById(id: String): UserProfileDto? =
        client.from(TABLE_PROFILES)
            .select {
                filter {
                    eq("id", id)
                }
            }
            .decodeSingleOrNull()

    /**
     * Prepara lo stato Auth prima di leggere o modificare la sessione.
     *
     * Il client Supabase inizializza e ricarica la sessione in modo asincrono. Senza questo
     * passaggio l'app potrebbe concludere che l'utente non sia autenticato mentre esiste
     * ancora una sessione persistita sul dispositivo.
     *
     * @throws io.github.jan.supabase.exceptions.SupabaseEncodingException se la sessione
     * persistita non può essere letta dal client Supabase
     * @sideEffects attende l'inizializzazione Auth e può ricaricare in memoria la sessione
     * salvata nello storage del client
     * @threadSafety sicura per l'uso da coroutine; eventuali race sullo stato Auth sono
     * gestite dal client Supabase
     */
    private suspend fun prepareAuthSession() {
        client.auth.awaitInitialization()
        if (client.auth.currentSessionOrNull() == null) {
            // Il client può avere una sessione persistita ma non ancora caricata in memoria.
            // Prima di decidere che l'utente sia disconnesso dobbiamo tentare il restore.
            // L'errore viene assorbito perché la validazione successiva deciderà se la
            // sessione locale è assente, recuperabile o da cancellare.
            runCatching { client.auth.loadFromStorage() }
        }
    }

    /**
     * Classifica un errore come indisponibilità di rete temporanea.
     *
     * Alcune eccezioni Supabase incapsulano la causa reale più in profondità nella chain
     * `cause`. Per questo il controllo attraversa tutta la catena invece di guardare solo
     * l'eccezione esterna.
     *
     * @return `true` se l'errore o una sua causa indicano assenza di rete o DNS non risolvibile
     * @sideEffects nessuno
     * @threadSafety pura; non legge né modifica stato condiviso
     * @complexity O(n), dove n è la profondità della catena delle cause
     */
    private fun Throwable.isNetworkUnavailable(): Boolean {
        var current: Throwable? = this
        while (current != null) {
            val message = current.message.orEmpty()
            if (
                // Manteniamo anche il controllo sul messaggio perché alcune piattaforme
                // wrappano l'UnknownHostException senza preservarne il tipo concreto.
                message.contains("Unable to resolve host", ignoreCase = true) ||
                message.contains("No address associated with hostname", ignoreCase = true) ||
                current is java.net.UnknownHostException
            ) {
                return true
            }
            current = current.cause
        }
        return false
    }

    private companion object {
        /**
         * Nome della tabella PostgREST che contiene i profili pubblici degli utenti.
         *
         * Centralizzare il nome evita stringhe duplicate nelle query e rende più sicuro un
         * eventuale riallineamento futuro con lo schema remoto Supabase. La tabella resta
         * separata da Supabase Auth perché Auth gestisce identità e sessioni, mentre
         * `profiles` contiene i dati applicativi visibili agli altri utenti.
         */
        const val TABLE_PROFILES = "profiles"
    }
}
