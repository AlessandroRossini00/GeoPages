package it.unipi.a.rossini6.geopages.data.repository

import it.unipi.a.rossini6.geopages.core.network.NetworkMonitor
import it.unipi.a.rossini6.geopages.data.mapper.toDomain
import it.unipi.a.rossini6.geopages.data.mapper.toDto
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabaseAuthService
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabaseStorageService
import it.unipi.a.rossini6.geopages.domain.model.UserProfile
import it.unipi.a.rossini6.geopages.domain.repository.ProfileRepository
import io.github.jan.supabase.exceptions.HttpRequestException
import io.ktor.client.plugins.HttpRequestTimeoutException
import java.util.Locale

/**
 * Repository profili con strategia offline-first sopra Supabase.
 *
 * Il repository scrive sempre prima sullo storage locale e prova poi ad allineare
 * Supabase. In questo modo il profilo resta usabile anche quando la rete sparisce
 * durante login, aggiornamento avatar o riapertura dell'app.
 *
 * @param authService servizio Supabase per sessione Auth e tabella `profiles`
 * @param storageService servizio Supabase Storage usato per normalizzare avatar locali in URL remoti
 * @param localProfileRepository repository locale usato come sorgente primaria della UI
 * @param networkMonitor servizio che distingue rete assente da sessione remota invalida
 * @sideEffects può leggere/scrivere Room, SharedPreferences, Supabase Auth, PostgREST e Storage
 * @threadSafety non mantiene stato mutabile proprio; concorrenza delegata ai repository e service sottostanti
 */
class RemoteProfileRepository(
    private val authService: SupabaseAuthService,
    private val storageService: SupabaseStorageService,
    private val localProfileRepository: LocalProfileRepository,
    private val networkMonitor: NetworkMonitor,
) : ProfileRepository {
    /**
     * Recupera l'utente corrente validando la sessione Supabase quando possibile.
     *
     * Se Supabase non è raggiungibile, una sessione locale già nota è sufficiente per
     * far proseguire l'app offline. Se invece siamo online e la sessione remota non è
     * valida, il riferimento locale viene pulito per evitare accessi con identità non
     * più confermata.
     *
     * @return profilo corrente, bozza locale per utenti remoti appena autenticati, oppure `null`
     * @throws android.database.SQLException se la persistenza locale fallisce
     * @sideEffects può salvare o aggiornare il profilo locale e l'utente corrente
     * @threadSafety sicura se invocata da coroutine; le scritture locali sono delegate a Room
     */
    override suspend fun getCurrentUser(): UserProfile? {
        val remoteUser = authService.validatedCurrentUser()
        if (remoteUser == null) {
            val localUser = localProfileRepository.getCurrentUser()
            // Dopo il primo login la sessione locale è parte del contratto offline-first:
            // senza rete, bloccare l'utente renderebbe inutilizzabili dati già presenti.
            if (!networkMonitor.isCurrentlyOnline() && localUser != null) {
                return localUser
            }
            // Online, l'autorità resta Supabase: una sessione non validata non deve
            // essere mascherata da dati locali potenzialmente obsoleti.
            localProfileRepository.clearCurrentUser()
            return null
        }

        val remoteProfile = getRemoteProfileByIdOrNull(remoteUser.id)
        if (remoteProfile != null) {
            localProfileRepository.saveProfile(remoteProfile)
            localProfileRepository.setCurrentUser(remoteProfile.id)
            return remoteProfile
        }

        val localRemoteProfile = localProfileRepository.getById(remoteUser.id)
        if (localRemoteProfile != null) {
            localProfileRepository.setCurrentUser(localRemoteProfile.id)
            return localRemoteProfile
        }

        val draftProfile = UserProfile(
            id = remoteUser.id,
            username = remoteUser.email
                ?.substringBefore("@")
                ?.replace(Regex("[^A-Za-z0-9_]"), "_")
                ?.lowercase(Locale.US)
                .orEmpty(),
            fullName = null,
            birthDate = null,
            avatarUri = null,
            createdAt = System.currentTimeMillis(),
        )
        localProfileRepository.saveProfile(draftProfile)
        localProfileRepository.setCurrentUser(draftProfile.id)
        return draftProfile
    }

    /**
     * Cerca un profilo remoto tramite username.
     *
     * Viene usato soprattutto per controlli di disponibilità e lookup pubblici; non
     * aggiorna automaticamente la cache locale perché la chiamata non identifica di per
     * sé l'utente corrente.
     *
     * @param username username pubblico da cercare su Supabase
     * @return profilo remoto, oppure `null` se non esiste o la rete non è disponibile
     * @sideEffects nessuno
     * @threadSafety sicura se invocata da coroutine
     */
    override suspend fun getByUsername(username: String): UserProfile? =
        getRemoteProfileByUsernameOrNull(username.trim())

    /**
     * Recupera un profilo privilegiando la copia locale.
     *
     * La lettura locale evita round-trip inutili e rende stabile la UI offline. Se il
     * profilo non è in Room, il repository prova Supabase e salva il risultato per le
     * letture successive.
     *
     * @param id identificativo del profilo
     * @return profilo locale o remoto, oppure `null` se non disponibile
     * @throws android.database.SQLException se il salvataggio locale del profilo remoto fallisce
     * @sideEffects può salvare in Room un profilo recuperato da Supabase
     * @threadSafety sicura se invocata da coroutine
     */
    override suspend fun getById(id: String): UserProfile? =
        localProfileRepository.getById(id)
            ?: getRemoteProfileByIdOrNull(id)
            ?.also { profile -> localProfileRepository.saveProfile(profile) }

    /**
     * Salva il profilo localmente e prova ad allinearlo con Supabase.
     *
     * Il commit locale avviene prima dell'upload remoto per non perdere modifiche quando
     * la rete cade. L'avatar, se presente, viene caricato su Storage e il profilo locale
     * viene aggiornato con l'URL remoto prima dell'upsert del record `profiles`.
     *
     * @param userProfile profilo da salvare
     * @throws Throwable per errori remoti diversi da indisponibilità di rete
     * @throws android.database.SQLException se il salvataggio locale fallisce
     * @sideEffects aggiorna Room, `CurrentUserStore`, Supabase Storage e la tabella `profiles`
     * @threadSafety sicura se invocata da coroutine; non mantiene stato mutabile interno
     */
    override suspend fun saveProfile(userProfile: UserProfile) {
        localProfileRepository.saveProfile(userProfile)
        localProfileRepository.setCurrentUser(userProfile.id)
        runCatching {
            val remoteProfile = userProfile.avatarUri
                ?.let { avatarUri ->
                    userProfile.copy(
                        avatarUri = storageService.uploadAvatar(
                            userId = userProfile.id,
                            avatarUri = avatarUri,
                        ),
                    )
                }
                ?: userProfile
            localProfileRepository.saveProfile(remoteProfile)
            localProfileRepository.setCurrentUser(remoteProfile.id)
            authService.upsertProfile(remoteProfile.toDto())
        }.onFailure { error ->
            // Il salvataggio locale è già avvenuto. Se manca solo la rete, bloccare
            // l'utente sarebbe contrario al contratto offline-first.
            if (!error.isNetworkUnavailable()) {
                throw error
            }
        }
    }

    /**
     * Recupera un profilo remoto per id senza propagare errori di connettività.
     *
     * Il repository offline-first usa questo helper come tentativo opportunistico: se la rete
     * o Supabase non rispondono, la cache locale resta la sorgente utilizzabile.
     *
     * @param id identificativo Supabase Auth del profilo
     * @return profilo remoto convertito nel dominio, oppure `null` se non recuperabile
     * @sideEffects può effettuare una lettura PostgREST
     * @threadSafety sicura per chiamate concorrenti; non modifica stato interno
     */
    private suspend fun getRemoteProfileByIdOrNull(id: String): UserProfile? =
        try {
            authService.getProfileById(id)?.toDomain()
        } catch (_: HttpRequestException) {
            null
        } catch (_: HttpRequestTimeoutException) {
            null
        }

    /**
     * Recupera un profilo remoto tramite username senza propagare errori di connettività.
     *
     * Questo lookup non aggiorna automaticamente Room perché viene usato anche per controlli
     * pubblici di disponibilità username, non solo per il profilo corrente.
     *
     * @param username username pubblico da cercare su Supabase
     * @return profilo remoto convertito nel dominio, oppure `null` se non recuperabile
     * @sideEffects può effettuare una lettura PostgREST
     * @threadSafety sicura per chiamate concorrenti; non modifica stato interno
     */
    private suspend fun getRemoteProfileByUsernameOrNull(username: String): UserProfile? =
        try {
            authService.getProfileByUsername(username)?.toDomain()
        } catch (_: HttpRequestException) {
            null
        } catch (_: HttpRequestTimeoutException) {
            null
        }

    /**
     * Classifica errori di rete temporanei che non devono annullare il salvataggio locale.
     *
     * Alcune librerie incapsulano l'errore reale nella catena delle cause; per questo il
     * controllo percorre l'intera chain invece di affidarsi solo al tipo dell'eccezione esterna.
     *
     * @return `true` se l'errore indica rete assente, DNS non risolvibile o timeout
     * @sideEffects nessuno
     * @threadSafety pura; non legge né modifica stato condiviso
     * @complexity O(n), dove n è la profondità della catena delle cause
     */
    private fun Throwable.isNetworkUnavailable(): Boolean {
        var current: Throwable? = this
        while (current != null) {
            val message = current.message.orEmpty()
            if (
                message.contains("Unable to resolve host", ignoreCase = true) ||
                message.contains("No address associated with hostname", ignoreCase = true) ||
                current is java.net.UnknownHostException ||
                current is HttpRequestTimeoutException
            ) {
                return true
            }
            current = current.cause
        }
        return false
    }
}
