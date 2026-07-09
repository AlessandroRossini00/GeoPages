package it.unipi.a.rossini6.geopages.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import it.unipi.a.rossini6.geopages.data.local.entity.UserProfileEntity

/**
 * DAO Room per i profili utente locali.
 *
 * I profili possono esistere anche senza una sessione remota attiva: l'app deve poter
 * riaprire l'utente corretto offline e mantenere una copia locale del profilo pubblico.
 * La scelta dell'utente corrente è gestita fuori dal DAO tramite `CurrentUserStore`.
 */
@Dao
interface UserProfileDao {
    /**
     * Recupera il profilo più recente come fallback dell'utente corrente.
     *
     * Questa query non è la fonte primaria dell'identità attiva: serve a mantenere
     * compatibilità con dati locali creati prima di salvare esplicitamente l'id utente
     * corrente nello store dedicato.
     *
     * @return profilo locale più recente, oppure `null` se non esistono profili
     * @throws android.database.SQLException se la query locale fallisce
     * @sideEffects nessuno
     * @threadSafety sicura se invocata da coroutine
     */
    @Query("SELECT * FROM user_profiles ORDER BY createdAt DESC LIMIT 1")
    suspend fun getCurrentUser(): UserProfileEntity?

    /**
     * Recupera un profilo tramite identificativo stabile.
     *
     * L'id coincide con l'identità applicativa dell'utente e può essere usato sia in locale
     * sia durante la sincronizzazione con un provider remoto.
     *
     * @param id identificativo univoco del profilo
     * @return profilo locale, oppure `null` se non presente
     * @throws android.database.SQLException se la query locale fallisce
     * @sideEffects nessuno
     * @threadSafety sicura se invocata da coroutine
     */
    @Query("SELECT * FROM user_profiles WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): UserProfileEntity?

    /**
     * Recupera un profilo tramite username con confronto case-insensitive.
     *
     * Lo username è un identificatore pubblico: trattarlo come case-insensitive evita
     * duplicati locali come `Mario` e `mario`, che sarebbero difficili da riconciliare
     * con una futura sorgente remota.
     *
     * @param username username pubblico da cercare
     * @return profilo associato allo username, oppure `null` se non esiste
     * @throws android.database.SQLException se la query locale fallisce
     * @sideEffects nessuno
     * @threadSafety sicura se invocata da coroutine
     */
    @Query("SELECT * FROM user_profiles WHERE lower(username) = lower(:username) LIMIT 1")
    suspend fun getByUsername(username: String): UserProfileEntity?

    /**
     * Rimuove profili locali duplicati che usano lo stesso username.
     *
     * Il profilo dell'utente corrente viene escluso dalla cancellazione: la funzione serve
     * a mantenere lo username unico localmente senza perdere l'identità che l'app sta
     * effettivamente usando.
     *
     * @param username username da mantenere unico nella cache locale
     * @param currentUserId id del profilo che non deve essere eliminato
     * @throws android.database.SQLException se la cancellazione fallisce
     * @sideEffects elimina profili locali con username duplicato e id diverso
     * @threadSafety sicura se invocata da coroutine; Room serializza la scrittura
     */
    @Query("DELETE FROM user_profiles WHERE lower(username) = lower(:username) AND id != :currentUserId")
    suspend fun deleteByUsernameExcept(username: String, currentUserId: String)

    /**
     * Salva o sostituisce il profilo locale.
     *
     * `REPLACE` è accettabile qui perché il profilo è una cache locale dell'identità
     * applicativa: quando arriva una versione aggiornata dello stesso id, deve diventare
     * la fonte usata dalle schermate senza mantenere copie precedenti.
     *
     * @param userProfile profilo già normalizzato da salvare in Room
     * @throws android.database.SQLException se la scrittura fallisce o viola vincoli locali
     * @sideEffects inserisce o sostituisce una riga nella tabella `user_profiles`
     * @threadSafety sicura se invocata da coroutine; Room serializza la scrittura
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(userProfile: UserProfileEntity)
}
