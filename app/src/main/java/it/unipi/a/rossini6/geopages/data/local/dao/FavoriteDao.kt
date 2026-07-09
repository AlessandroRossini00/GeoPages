package it.unipi.a.rossini6.geopages.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import it.unipi.a.rossini6.geopages.data.local.entity.DiaryPageEntity
import it.unipi.a.rossini6.geopages.data.local.entity.FavoriteEntity
import kotlinx.coroutines.flow.Flow

/**
 * DAO Room per i preferiti locali.
 *
 * La rimozione di un preferito è modellata come soft delete finché il remoto non la
 * conferma. Il record resta quindi disponibile alla sync come operazione pendente e
 * viene rimosso dalla tabella locale solo dopo l'avvenuto allineamento.
 */
@Dao
interface FavoriteDao {
    /**
     * Recupera il record preferito associato a una coppia utente-pagina.
     *
     * Viene usata dall'azione aggiungi/rimuovi preferito per decidere se creare un nuovo
     * record, riattivarne uno già rimosso localmente o marcare come rimosso quello attivo.
     *
     * @param userId identificativo dell'utente proprietario del preferito
     * @param pageId identificativo della pagina collegata
     * @return record preferito esistente, anche se cancellato logicamente, oppure `null`
     * @throws android.database.SQLException se la query locale fallisce
     * @sideEffects nessuno
     * @threadSafety sicura se invocata da coroutine
     */
    @Query("SELECT * FROM favorites WHERE userId = :userId AND pageId = :pageId LIMIT 1")
    suspend fun getByUserAndPage(userId: String, pageId: String): FavoriteEntity?

    /**
     * Osserva i preferiti attivi di un utente.
     *
     * I record cancellati logicamente restano esclusi dalla UI ma rimangono nel database
     * finché la sincronizzazione non conferma la cancellazione remota.
     *
     * @param userId identificativo dell'utente proprietario dei preferiti
     * @return stream dei preferiti attivi ordinati dal più recente
     * @throws android.database.SQLException se Room non riesce a osservare la tabella
     * @sideEffects nessuno
     * @threadSafety sicura; Room gestisce invalidazioni e osservatori
     */
    @Query("SELECT * FROM favorites WHERE userId = :userId AND isDeleted = 0 ORDER BY createdAt DESC")
    fun observeByUser(userId: String): Flow<List<FavoriteEntity>>

    /**
     * Recupera i preferiti con uno specifico stato di sincronizzazione.
     *
     * La sync usa questa query sia per upload di nuovi preferiti sia per cancellazioni
     * pendenti; l'ordinamento crescente privilegia le operazioni più vecchie.
     *
     * @param syncStatus stato operativo da cercare, ad esempio `PENDING_UPLOAD` o `PENDING_DELETE`
     * @return snapshot dei preferiti che corrispondono allo stato richiesto
     * @throws android.database.SQLException se la query locale fallisce
     * @sideEffects nessuno
     * @threadSafety sicura se invocata da coroutine
     */
    @Query("SELECT * FROM favorites WHERE syncStatus = :syncStatus ORDER BY createdAt ASC")
    suspend fun getBySyncStatus(syncStatus: String): List<FavoriteEntity>

    /**
     * Osserva quanti preferiti richiedono ancora lavoro di sincronizzazione.
     *
     * Il conteggio include sia upload sia delete pendenti, perché entrambi rappresentano
     * divergenze tra Room e il remoto.
     *
     * @param syncedStatus valore che rappresenta i record già sincronizzati
     * @return stream con il numero di preferiti non ancora allineati
     * @throws android.database.SQLException se Room non riesce a osservare la tabella
     * @sideEffects nessuno
     * @threadSafety sicura; Room gestisce invalidazioni e osservatori
     */
    @Query("SELECT COUNT(*) FROM favorites WHERE syncStatus != :syncedStatus")
    fun observePendingSyncCount(syncedStatus: String): Flow<Int>

    /**
     * Osserva le pagine preferite attive di un utente.
     *
     * La join nasconde alla UI i dettagli del record `Favorite`: la schermata Preferiti
     * deve mostrare pagine leggibili, mentre `isDeleted` e `syncStatus` restano dettagli
     * operativi del layer data.
     *
     * @param userId identificativo dell'utente proprietario dei preferiti
     * @return stream delle pagine preferite attive ordinate per data di aggiunta ai preferiti
     * @throws android.database.SQLException se Room non riesce a osservare le tabelle coinvolte
     * @sideEffects nessuno
     * @threadSafety sicura; Room gestisce invalidazioni e osservatori
     */
    @Transaction
    @Query(
        """
        SELECT diary_pages.* FROM diary_pages
        INNER JOIN favorites ON favorites.pageId = diary_pages.id
        WHERE favorites.userId = :userId AND favorites.isDeleted = 0
        ORDER BY favorites.createdAt DESC
        """,
    )
    fun observeFavoritePages(userId: String): Flow<List<DiaryPageEntity>>

    /**
     * Inserisce un nuovo preferito locale.
     *
     * `ABORT` è intenzionale: la coppia utente-pagina è vincolata a un solo preferito.
     * Se esiste già un record, il repository deve decidere se riattivarlo o marcarlo
     * cancellato, non sovrascriverlo implicitamente.
     *
     * @param favorite entity già validata e pronta per la persistenza
     * @throws android.database.SQLException se l'inserimento fallisce o viola vincoli locali
     * @sideEffects aggiunge una riga alla tabella `favorites`
     * @threadSafety sicura se invocata da coroutine; Room serializza la scrittura
     */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(favorite: FavoriteEntity)

    /**
     * Inserisce o aggiorna un insieme di preferiti.
     *
     * Viene usata da refresh remoto e sync perché lo stesso preferito può cambiare stato
     * operativo senza cambiare identità.
     *
     * @param favorites entity da fondere nella tabella locale
     * @throws android.database.SQLException se l'upsert fallisce
     * @sideEffects inserisce o aggiorna righe nella tabella `favorites`
     * @threadSafety sicura se invocata da coroutine; Room serializza le scritture
     */
    @Upsert
    suspend fun upsertAll(favorites: List<FavoriteEntity>)

    /**
     * Sostituisce i preferiti attivi sincronizzati di un utente con lo stato remoto.
     *
     * La sostituzione riguarda solo preferiti attivi e già sincronizzati. I record
     * `PENDING_UPLOAD` e `PENDING_DELETE` preservano azioni locali che il server non ha
     * ancora osservato e non devono essere cancellati da un refresh.
     *
     * @param userId utente di cui allineare i preferiti attivi
     * @param favorites preferiti remoti da salvare come fotografia autoritativa
     * @param remotePageIds id delle pagine ancora preferite sul remoto
     * @param syncedStatus valore che identifica i record già allineati e quindi cancellabili
     * @throws android.database.SQLException se una query della transazione fallisce
     * @sideEffects inserisce, aggiorna o elimina preferiti attivi già sincronizzati
     * @threadSafety sicura se invocata da coroutine; Room esegue il blocco in transazione
     */
    @Transaction
    suspend fun replaceSyncedActiveFromRemote(
        userId: String,
        favorites: List<FavoriteEntity>,
        remotePageIds: List<String>,
        syncedStatus: String,
    ) {
        upsertAll(favorites)

        if (remotePageIds.isEmpty()) {
            deleteAllSyncedActiveByUser(
                userId = userId,
                syncedStatus = syncedStatus,
            )
        } else {
            deleteSyncedActiveMissingFromRemote(
                userId = userId,
                remotePageIds = remotePageIds,
                syncedStatus = syncedStatus,
            )
        }
    }

    /**
     * Elimina preferiti attivi sincronizzati non più presenti sul remoto.
     *
     * Questa query completa il refresh autoritativo dei preferiti attivi. Non tocca i
     * record cancellati logicamente o pendenti, perché quelli rappresentano eventi locali
     * che devono ancora essere sincronizzati.
     *
     * @param userId utente a cui limitare la cancellazione
     * @param remotePageIds id delle pagine ancora preferite sul remoto
     * @param syncedStatus valore che identifica i record cancellabili perché già sincronizzati
     * @throws android.database.SQLException se la cancellazione fallisce
     * @sideEffects elimina righe dalla tabella `favorites`
     * @threadSafety sicura se invocata da coroutine; chiamata normalmente dentro transazione
     */
    @Query(
        """
        DELETE FROM favorites
        WHERE userId = :userId
        AND syncStatus = :syncedStatus
        AND isDeleted = 0
        AND pageId NOT IN (:remotePageIds)
        """,
    )
    suspend fun deleteSyncedActiveMissingFromRemote(
        userId: String,
        remotePageIds: List<String>,
        syncedStatus: String,
    )

    /**
     * Elimina tutti i preferiti attivi sincronizzati di un utente.
     *
     * Viene usata quando il remoto restituisce una lista vuota di preferiti attivi.
     * I preferiti pendenti restano esclusi per non perdere azioni offline.
     *
     * @param userId utente di cui cancellare la cache sincronizzata dei preferiti attivi
     * @param syncedStatus valore che identifica i record cancellabili perché già sincronizzati
     * @throws android.database.SQLException se la cancellazione fallisce
     * @sideEffects elimina righe dalla tabella `favorites`
     * @threadSafety sicura se invocata da coroutine; chiamata normalmente dentro transazione
     */
    @Query(
        """
        DELETE FROM favorites
        WHERE userId = :userId
        AND syncStatus = :syncedStatus
        AND isDeleted = 0
        """,
    )
    suspend fun deleteAllSyncedActiveByUser(
        userId: String,
        syncedStatus: String,
    )

    /**
     * Marca un preferito come cancellato senza rimuoverlo fisicamente.
     *
     * La cancellazione logica è necessaria per l'offline-first: se l'utente rimuove un
     * preferito senza rete, il record deve rimanere disponibile alla sync come evento
     * `PENDING_DELETE`.
     *
     * @param userId utente proprietario del preferito
     * @param pageId pagina rimossa dai preferiti
     * @param syncStatus stato da assegnare alla cancellazione, normalmente `PENDING_DELETE`
     * @throws android.database.SQLException se l'aggiornamento fallisce
     * @sideEffects aggiorna `isDeleted` e `syncStatus` del record selezionato
     * @threadSafety sicura se invocata da coroutine
     */
    @Query(
        """
        UPDATE favorites
        SET isDeleted = 1, syncStatus = :syncStatus
        WHERE userId = :userId AND pageId = :pageId
        """,
    )
    suspend fun markDeletedByUserAndPage(userId: String, pageId: String, syncStatus: String)

    /**
     * Elimina fisicamente un preferito locale.
     *
     * Deve essere usata solo dopo conferma remota della cancellazione. Durante l'interazione
     * utente si usa la cancellazione logica, così la sync non perde l'evento da inviare.
     *
     * @param userId utente proprietario del preferito
     * @param pageId pagina associata al preferito
     * @throws android.database.SQLException se la cancellazione fallisce
     * @sideEffects elimina una riga dalla tabella `favorites`
     * @threadSafety sicura se invocata da coroutine
     */
    @Query("DELETE FROM favorites WHERE userId = :userId AND pageId = :pageId")
    suspend fun hardDeleteByUserAndPage(userId: String, pageId: String)

    /**
     * Aggiorna lo stato di sincronizzazione di un preferito.
     *
     * La sync usa questo metodo dopo upload riuscito per confermare un preferito senza
     * riscrivere l'intera entity.
     *
     * @param id identificativo del preferito da aggiornare
     * @param syncStatus nuovo stato operativo da salvare
     * @throws android.database.SQLException se l'aggiornamento fallisce
     * @sideEffects modifica il campo `syncStatus` del preferito selezionato
     * @threadSafety sicura se invocata da coroutine
     */
    @Query("UPDATE favorites SET syncStatus = :syncStatus WHERE id = :id")
    suspend fun updateSyncStatus(id: String, syncStatus: String)
}
