package it.unipi.a.rossini6.geopages.data.repository

import it.unipi.a.rossini6.geopages.data.local.dao.UserProfileDao
import it.unipi.a.rossini6.geopages.data.local.cache.CurrentUserStore
import it.unipi.a.rossini6.geopages.data.mapper.toDomain
import it.unipi.a.rossini6.geopages.data.mapper.toEntity
import it.unipi.a.rossini6.geopages.domain.model.UserProfile
import it.unipi.a.rossini6.geopages.domain.repository.ProfileRepository

/**
 * Repository locale dei profili utente.
 *
 * Incapsula Room e la piccola cache dell'utente corrente, in modo che il dominio
 * non dipenda né dalle Entity né dalla strategia usata per ricordare la sessione locale.
 * Le operazioni sospese devono essere invocate da coroutine; Room gestisce la
 * serializzazione delle scritture a livello di database.
 *
 * @param userProfileDao DAO Room responsabile della tabella `user_profiles`
 * @param currentUserStore store SharedPreferences che conserva l'id del profilo attivo
 * sul dispositivo
 * @sideEffects può leggere e scrivere Room e SharedPreferences attraverso le funzioni pubbliche
 * @threadSafety non mantiene stato mutabile proprio; la concorrenza è delegata a Room e
 * SharedPreferences
 */
class LocalProfileRepository(
    private val userProfileDao: UserProfileDao,
    private val currentUserStore: CurrentUserStore,
) : ProfileRepository {
    /**
     * Recupera il profilo associato all'utente corrente locale.
     *
     * Prima usa l'id salvato in `CurrentUserStore`, perché è l'unico modo affidabile
     * per distinguere l'utente attivo quando nel database esistono più profili.
     * Il fallback su `getCurrentUser()` mantiene compatibilità con dati locali creati
     * prima dell'introduzione della cache esplicita.
     *
     * @return profilo corrente convertito nel modello di dominio, oppure `null` se non esiste
     * @throws android.database.SQLException se Room non riesce a leggere il database
     * @sideEffects nessuno
     * @threadSafety sicura se invocata da coroutine; l'accesso concorrente è delegato a Room
     */
    override suspend fun getCurrentUser(): UserProfile? =
        currentUserStore.getCurrentUserId()
            ?.let { userId -> userProfileDao.getById(userId) }
            ?.toDomain()
            ?: userProfileDao.getCurrentUser()?.toDomain()

    /**
     * Recupera un profilo locale tramite id stabile.
     *
     * L'id coincide con l'identità applicativa dell'utente e resta valido anche quando
     * in futuro il profilo viene sincronizzato con Supabase.
     *
     * @param id identificativo univoco del profilo
     * @return profilo locale, oppure `null` se non è presente in Room
     * @throws android.database.SQLException se la query locale fallisce
     * @sideEffects nessuno
     * @threadSafety sicura se invocata da coroutine; l'accesso concorrente è delegato a Room
     */
    override suspend fun getById(id: String): UserProfile? =
        userProfileDao.getById(id)?.toDomain()

    /**
     * Recupera un profilo locale tramite username.
     *
     * Il trim viene applicato qui per rendere coerenti i lookup provenienti da UI,
     * use case o sincronizzazione, evitando duplicazioni dovute a spazi accidentali.
     *
     * @param username username pubblico cercato nel database locale
     * @return profilo associato allo username, oppure `null` se non esiste
     * @throws android.database.SQLException se la query locale fallisce
     * @sideEffects nessuno
     * @threadSafety sicura se invocata da coroutine; l'accesso concorrente è delegato a Room
     */
    override suspend fun getByUsername(username: String): UserProfile? =
        userProfileDao.getByUsername(username.trim())?.toDomain()

    /**
     * Salva il profilo locale mantenendo un solo proprietario per username.
     *
     * La rimozione preventiva degli altri profili con lo stesso username evita collisioni
     * locali quando l'utente modifica il proprio profilo offline o dopo un cambio account.
     * La validazione di business resta nei use case; qui si applica solo la coerenza
     * richiesta dalla persistenza locale.
     *
     * @param userProfile profilo di dominio da convertire e salvare in Room
     * @throws android.database.SQLException se la scrittura locale fallisce
     * @sideEffects modifica la tabella dei profili locali
     * @threadSafety sicura se invocata da coroutine; Room serializza le scritture
     */
    override suspend fun saveProfile(userProfile: UserProfile) {
        if (userProfile.username.isNotBlank()) {
            userProfileDao.deleteByUsernameExcept(
                username = userProfile.username,
                currentUserId = userProfile.id,
            )
        }
        userProfileDao.upsert(userProfile.toEntity())
    }

    /**
     * Memorizza l'utente considerato attivo sul dispositivo.
     *
     * Questa scelta è locale e non implica autenticazione remota: serve solo a riaprire
     * l'app sul profilo corretto nel flusso offline-first.
     *
     * @param userId identificativo del profilo da trattare come corrente
     * @sideEffects aggiorna `CurrentUserStore`
     * @threadSafety sicura per l'uso previsto su singolo processo applicativo
     */
    fun setCurrentUser(userId: String) {
        currentUserStore.setCurrentUserId(userId)
    }

    /**
     * Rimuove il riferimento locale all'utente corrente.
     *
     * Non cancella il profilo da Room: i dati locali restano disponibili per eventuali
     * scenari offline o per un successivo login dello stesso utente.
     *
     * @sideEffects svuota `CurrentUserStore`
     * @threadSafety sicura per l'uso previsto su singolo processo applicativo
     */
    fun clearCurrentUser() {
        currentUserStore.clear()
    }
}
