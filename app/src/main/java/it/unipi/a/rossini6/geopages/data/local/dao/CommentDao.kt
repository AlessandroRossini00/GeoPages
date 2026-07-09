package it.unipi.a.rossini6.geopages.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import it.unipi.a.rossini6.geopages.data.local.entity.CommentEntity
import kotlinx.coroutines.flow.Flow

@Dao
/**
 * DAO Room per comment: espone query sospendibili e Flow osservabili.
 */
interface CommentDao {
    /**
     * Osserva le variazioni dei dati e restituisce un flusso aggiornato nel tempo.
     *
     * La query resta dichiarativa: Room genera l'implementazione e propaga eventuali errori SQL.
     *
     * @param pageId Identificativo della pagina interessata dall'operazione.
     * @return Nessun valore; eventuali esiti vengono esposti tramite stato, callback o eccezioni propagate.
     */
    @Query("SELECT * FROM comments WHERE pageId = :pageId ORDER BY createdAt ASC")
    fun observeByPageId(pageId: String): Flow<List<CommentEntity>>

    /**
     * Recupera i dati richiesti dal livello sottostante.
     *
     * La query resta dichiarativa: Room genera l'implementazione e propaga eventuali errori SQL.
     *
     * @param syncStatus Stato di sincronizzazione da applicare o interrogare.
     * @return Nessun valore; eventuali esiti vengono esposti tramite stato, callback o eccezioni propagate.
     */
    @Query("SELECT * FROM comments WHERE syncStatus = :syncStatus ORDER BY createdAt ASC")
    suspend fun getBySyncStatus(syncStatus: String): List<CommentEntity>

    /**
     * Osserva le variazioni dei dati e restituisce un flusso aggiornato nel tempo.
     *
     * La query resta dichiarativa: Room genera l'implementazione e propaga eventuali errori SQL.
     *
     * @param syncedStatus Valore di sync che identifica i record già allineati.
     * @return Nessun valore; eventuali esiti vengono esposti tramite stato, callback o eccezioni propagate.
     */
    @Query("SELECT COUNT(*) FROM comments WHERE syncStatus != :syncedStatus")
    fun observePendingSyncCount(syncedStatus: String): Flow<Int>

    /**
     * Crea o aggiorna il dato mantenendo il confine tra dominio e persistenza.
     *
     * La query resta dichiarativa: Room genera l'implementazione e propaga eventuali errori SQL.
     *
     * @param comment Modello di dominio del commento da persistere o sincronizzare.
     * @return Nessun valore; eventuali esiti vengono esposti tramite stato, callback o eccezioni propagate.
     */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(comment: CommentEntity)

    /**
     * Crea o aggiorna il dato mantenendo il confine tra dominio e persistenza.
     *
     * La query resta dichiarativa: Room genera l'implementazione e propaga eventuali errori SQL.
     *
     * @param comments Elenco di commenti da inserire o allineare con la sorgente remota.
     * @return Nessun valore; eventuali esiti vengono esposti tramite stato, callback o eccezioni propagate.
     */
    @Upsert
    suspend fun upsertAll(comments: List<CommentEntity>)

    /**
     * Sostituisce i commenti sincronizzati di una pagina con lo stato arrivato dal remoto.
     *
     * La transazione è necessaria perché upsert e cancellazione dei record non più presenti
     * devono essere osservati come un unico aggiornamento atomico da Room. La funzione
     * elimina solo commenti con `syncStatus` già sincronizzato: eventuali commenti creati
     * offline restano nel database finché la sync non li carica.
     *
     * @param pageId pagina di cui allineare i commenti sincronizzati
     * @param comments commenti remoti da salvare come fotografia autoritativa della pagina
     * @param syncedStatus valore che identifica i record già allineati con il remoto
     * @throws android.database.SQLException se una query della transazione fallisce
     * @sideEffects inserisce, aggiorna o elimina commenti locali già sincronizzati
     * @threadSafety sicura se invocata da coroutine; Room esegue il blocco in transazione
     */
    @Transaction
    suspend fun replaceSyncedByPageFromRemote(
        pageId: String,
        comments: List<CommentEntity>,
        syncedStatus: String,
    ) {
        upsertAll(comments)
        if (comments.isEmpty()) {
            deleteAllSyncedByPage(pageId = pageId, syncedStatus = syncedStatus)
        } else {
            deleteSyncedByPageMissingFromRemote(
                pageId = pageId,
                remoteIds = comments.map { comment -> comment.id },
                syncedStatus = syncedStatus,
            )
        }
    }

    /**
     * Elimina i commenti sincronizzati che non esistono più nel risultato remoto.
     *
     * Questa query completa il refresh autoritativo: dopo l'upsert dei commenti remoti,
     * rimuove solo i record `SYNCED` assenti da `remoteIds`, preservando i commenti
     * locali ancora pendenti.
     *
     * @param pageId pagina a cui limitare la cancellazione
     * @param remoteIds identificativi dei commenti ancora presenti sul remoto
     * @param syncedStatus valore che identifica i record cancellabili perché già sincronizzati
     * @throws android.database.SQLException se la cancellazione fallisce
     * @sideEffects elimina righe dalla tabella `comments`
     * @threadSafety sicura se invocata da coroutine; chiamata normalmente dentro transazione
     */
    @Query(
        """
        DELETE FROM comments
        WHERE pageId = :pageId
        AND syncStatus = :syncedStatus
        AND id NOT IN (:remoteIds)
        """,
    )
    suspend fun deleteSyncedByPageMissingFromRemote(
        pageId: String,
        remoteIds: List<String>,
        syncedStatus: String,
    )

    /**
     * Elimina tutti i commenti sincronizzati di una pagina.
     *
     * Viene usata quando il remoto restituisce una lista vuota: significa che, per quella
     * pagina, nessun commento già sincronizzato deve restare in cache locale. I commenti
     * pendenti non vengono toccati perché non sono ancora stati osservati dal server.
     *
     * @param pageId pagina di cui cancellare la cache sincronizzata
     * @param syncedStatus valore che identifica i record cancellabili perché già sincronizzati
     * @throws android.database.SQLException se la cancellazione fallisce
     * @sideEffects elimina righe dalla tabella `comments`
     * @threadSafety sicura se invocata da coroutine; chiamata normalmente dentro transazione
     */
    @Query(
        """
        DELETE FROM comments
        WHERE pageId = :pageId
        AND syncStatus = :syncedStatus
        """,
    )
    suspend fun deleteAllSyncedByPage(pageId: String, syncedStatus: String)

    /**
     * Esegue l'operazione pubblica esposta da questo componente.
     *
     * La query resta dichiarativa: Room genera l'implementazione e propaga eventuali errori SQL.
     *
     * @param id Identificativo stabile del record da recuperare o aggiornare.
     * @param syncStatus Stato di sincronizzazione da applicare o interrogare.
     * @return Nessun valore; eventuali esiti vengono esposti tramite stato, callback o eccezioni propagate.
     */
    @Query("UPDATE comments SET syncStatus = :syncStatus WHERE id = :id")
    suspend fun updateSyncStatus(id: String, syncStatus: String)
}
