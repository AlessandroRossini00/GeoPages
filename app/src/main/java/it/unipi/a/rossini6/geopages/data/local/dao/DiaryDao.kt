package it.unipi.a.rossini6.geopages.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import it.unipi.a.rossini6.geopages.data.local.entity.DiaryEntity
import kotlinx.coroutines.flow.Flow

/**
 * DAO Room per la persistenza locale dei diari.
 *
 * Questo DAO è usato sia dalla UI offline-first sia dai processi di sincronizzazione.
 * Le query distinguono intenzionalmente tra record già `SYNCED` e record pendenti:
 * durante un refresh remoto non devono mai essere eliminati i diari creati offline.
 */
@Dao
interface DiaryDao {
    /**
     * Osserva tutti i diari locali ordinati dal più recente.
     *
     * La mappa deve reagire automaticamente a creazioni locali, refresh remoti e cambi
     * di stato della sincronizzazione; per questo la query espone un `Flow` invece di
     * uno snapshot singolo.
     *
     * @return stream dei diari locali ordinati per data di creazione decrescente
     * @throws android.database.SQLException se Room non riesce a osservare la tabella
     * @sideEffects nessuno
     * @threadSafety sicura; Room gestisce invalidazioni e osservatori
     */
    @Query("SELECT * FROM diaries ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DiaryEntity>>

    /**
     * Recupera un diario locale tramite identificativo stabile.
     *
     * Gli id sono UUID string perché devono poter essere creati offline e poi riutilizzati
     * durante la futura sincronizzazione remota senza dipendere da id autoincrementali.
     *
     * @param id identificativo univoco del diario
     * @return diario locale, oppure `null` se non esiste
     * @throws android.database.SQLException se la query locale fallisce
     * @sideEffects nessuno
     * @threadSafety sicura se invocata da coroutine
     */
    @Query("SELECT * FROM diaries WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DiaryEntity?

    /**
     * Recupera i diari con uno specifico stato di sincronizzazione.
     *
     * L'ordinamento crescente consente ai processi di sync di caricare prima i record più
     * vecchi, riducendo il rischio di lasciare indietro contenuti creati da più tempo.
     *
     * @param syncStatus stato operativo da cercare, ad esempio `PENDING_UPLOAD`
     * @return snapshot dei diari che corrispondono allo stato richiesto
     * @throws android.database.SQLException se la query locale fallisce
     * @sideEffects nessuno
     * @threadSafety sicura se invocata da coroutine
     */
    @Query("SELECT * FROM diaries WHERE syncStatus = :syncStatus ORDER BY createdAt ASC")
    suspend fun getBySyncStatus(syncStatus: String): List<DiaryEntity>

    /**
     * Recupera uno snapshot di tutti i diari locali.
     *
     * Questa variante non osservabile è utile per operazioni batch o sincronizzazioni che
     * devono lavorare su uno stato puntuale del database.
     *
     * @return lista corrente dei diari ordinati per data di creazione decrescente
     * @throws android.database.SQLException se la query locale fallisce
     * @sideEffects nessuno
     * @threadSafety sicura se invocata da coroutine
     */
    @Query("SELECT * FROM diaries ORDER BY createdAt DESC")
    suspend fun getAll(): List<DiaryEntity>

    /**
     * Osserva quanti diari non sono ancora allineati con il remoto.
     *
     * Il conteggio è separato dalla lista dei diari perché la UI o un worker possono
     * mostrare stato di sincronizzazione senza caricare record completi.
     *
     * @param syncedStatus valore che rappresenta i record già sincronizzati
     * @return stream con il numero di diari pendenti o in stato operativo diverso da `SYNCED`
     * @throws android.database.SQLException se Room non riesce a osservare la tabella
     * @sideEffects nessuno
     * @threadSafety sicura; Room gestisce invalidazioni e osservatori
     */
    @Query("SELECT COUNT(*) FROM diaries WHERE syncStatus != :syncedStatus")
    fun observePendingSyncCount(syncedStatus: String): Flow<Int>

    /**
     * Inserisce un nuovo diario locale.
     *
     * La strategia `ABORT` è intenzionale: un conflitto sull'id indica un problema di
     * generazione o riuso del record e deve emergere invece di sovrascrivere dati esistenti.
     *
     * @param diary entity già validata e pronta per la persistenza
     * @throws android.database.SQLException se l'inserimento fallisce o viola vincoli locali
     * @sideEffects aggiunge una riga alla tabella `diaries`
     * @threadSafety sicura se invocata da coroutine; Room serializza la scrittura
     */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(diary: DiaryEntity)

    /**
     * Inserisce o aggiorna un insieme di diari.
     *
     * Viene usata dai refresh remoti e dalla sync perché lo stesso id può arrivare più
     * volte con campi aggiornati, ad esempio URI remoti dei media dopo un upload.
     *
     * @param diaries entity da fondere nella tabella locale
     * @throws android.database.SQLException se l'upsert fallisce
     * @sideEffects inserisce o aggiorna righe nella tabella `diaries`
     * @threadSafety sicura se invocata da coroutine; Room serializza le scritture
     */
    @Upsert
    suspend fun upsertAll(diaries: List<DiaryEntity>)

    /**
     * Sostituisce tutti i diari sincronizzati con la fotografia arrivata dal remoto.
     *
     * La transazione rende atomica la sequenza upsert + cancellazione dei record non più
     * presenti. La cancellazione riguarda solo `syncedStatus`: i diari creati offline
     * non sono ancora noti al server e devono restare in Room.
     *
     * @param diaries elenco remoto autoritativo da mantenere localmente
     * @param syncedStatus valore che identifica i record già allineati e quindi cancellabili
     * @throws android.database.SQLException se una query della transazione fallisce
     * @sideEffects inserisce, aggiorna o elimina diari locali già sincronizzati
     * @threadSafety sicura se invocata da coroutine; Room esegue il blocco in transazione
     */
    @Transaction
    suspend fun replaceSyncedFromRemote(
        diaries: List<DiaryEntity>,
        syncedStatus: String,
    ) {
        upsertAll(diaries)
        if (diaries.isEmpty()) {
            // Room/SQLite non devono ricevere un NOT IN con lista vuota: una query dedicata
            // rende esplicito che il remoto non contiene alcun diario sincronizzato.
            deleteAllSynced(syncedStatus)
        } else {
            deleteSyncedMissingFromRemote(
                remoteIds = diaries.map { diary -> diary.id },
                syncedStatus = syncedStatus,
            )
        }
    }

    /**
     * Sostituisce i diari sincronizzati presenti in una specifica area geografica.
     *
     * Questa variante limita il refresh alla bounding box calcolata dal repository:
     * evita di cancellare diari sincronizzati fuori dall'area che il remoto non ha
     * restituito perché non facevano parte della ricerca corrente.
     *
     * @param diaries elenco remoto autoritativo per l'area richiesta
     * @param syncedStatus valore che identifica i record già allineati e quindi cancellabili
     * @param minLatitude limite sud della bounding box
     * @param maxLatitude limite nord della bounding box
     * @param minLongitude limite ovest della bounding box
     * @param maxLongitude limite est della bounding box
     * @throws android.database.SQLException se una query della transazione fallisce
     * @sideEffects inserisce, aggiorna o elimina diari locali sincronizzati nell'area
     * @threadSafety sicura se invocata da coroutine; Room esegue il blocco in transazione
     */
    @Transaction
    suspend fun replaceSyncedNearbyFromRemote(
        diaries: List<DiaryEntity>,
        syncedStatus: String,
        minLatitude: Double,
        maxLatitude: Double,
        minLongitude: Double,
        maxLongitude: Double,
    ) {
        upsertAll(diaries)
        if (diaries.isEmpty()) {
            deleteAllSyncedInBounds(
                syncedStatus = syncedStatus,
                minLatitude = minLatitude,
                maxLatitude = maxLatitude,
                minLongitude = minLongitude,
                maxLongitude = maxLongitude,
            )
        } else {
            deleteSyncedInBoundsMissingFromRemote(
                remoteIds = diaries.map { diary -> diary.id },
                syncedStatus = syncedStatus,
                minLatitude = minLatitude,
                maxLatitude = maxLatitude,
                minLongitude = minLongitude,
                maxLongitude = maxLongitude,
            )
        }
    }


    /**
     * Elimina i diari sincronizzati che non esistono più nel risultato remoto globale.
     *
     * È la fase di cleanup del refresh autoritativo: dopo l'upsert, qualsiasi record
     * `SYNCED` non presente in `remoteIds` viene considerato rimosso dal server.
     *
     * @param remoteIds identificativi dei diari ancora presenti sul remoto
     * @param syncedStatus valore che identifica i record cancellabili perché già sincronizzati
     * @throws android.database.SQLException se la cancellazione fallisce
     * @sideEffects elimina righe dalla tabella `diaries`
     * @threadSafety sicura se invocata da coroutine; chiamata normalmente dentro transazione
     */
    @Query(
        """
        DELETE FROM diaries
        WHERE syncStatus = :syncedStatus
        AND id NOT IN (:remoteIds)
        """,
    )
    suspend fun deleteSyncedMissingFromRemote(remoteIds: List<String>, syncedStatus: String)

    /**
     * Elimina tutti i diari locali già sincronizzati.
     *
     * Viene usata quando il remoto restituisce una fotografia globale vuota. I record
     * pendenti non vengono toccati perché rappresentano lavoro locale non ancora caricato.
     *
     * @param syncedStatus valore che identifica i record cancellabili perché già sincronizzati
     * @throws android.database.SQLException se la cancellazione fallisce
     * @sideEffects elimina righe dalla tabella `diaries`
     * @threadSafety sicura se invocata da coroutine; chiamata normalmente dentro transazione
     */
    @Query("DELETE FROM diaries WHERE syncStatus = :syncedStatus")
    suspend fun deleteAllSynced(syncedStatus: String)

    /**
     * Elimina i diari sincronizzati mancanti dal risultato remoto di una bounding box.
     *
     * Il filtro geografico è essenziale: una query remota vicina non può autorizzare la
     * rimozione di diari sincronizzati fuori dall'area interrogata.
     *
     * @param remoteIds identificativi dei diari ancora presenti sul remoto nell'area
     * @param syncedStatus valore che identifica i record cancellabili perché già sincronizzati
     * @param minLatitude limite sud della bounding box
     * @param maxLatitude limite nord della bounding box
     * @param minLongitude limite ovest della bounding box
     * @param maxLongitude limite est della bounding box
     * @throws android.database.SQLException se la cancellazione fallisce
     * @sideEffects elimina righe sincronizzate dalla tabella `diaries` entro i limiti indicati
     * @threadSafety sicura se invocata da coroutine; chiamata normalmente dentro transazione
     */
    @Query(
        """
        DELETE FROM diaries
        WHERE syncStatus = :syncedStatus
        AND latitude BETWEEN :minLatitude AND :maxLatitude
        AND longitude BETWEEN :minLongitude AND :maxLongitude
        AND id NOT IN (:remoteIds)
        """,
    )
    suspend fun deleteSyncedInBoundsMissingFromRemote(
        remoteIds: List<String>,
        syncedStatus: String,
        minLatitude: Double,
        maxLatitude: Double,
        minLongitude: Double,
        maxLongitude: Double,
    )

    /**
     * Elimina tutti i diari sincronizzati dentro una bounding box.
     *
     * Viene usata quando il remoto non restituisce alcun diario per l'area cercata.
     * Anche qui la cancellazione è limitata ai record già sincronizzati per preservare
     * diari creati offline nello stesso luogo.
     *
     * @param syncedStatus valore che identifica i record cancellabili perché già sincronizzati
     * @param minLatitude limite sud della bounding box
     * @param maxLatitude limite nord della bounding box
     * @param minLongitude limite ovest della bounding box
     * @param maxLongitude limite est della bounding box
     * @throws android.database.SQLException se la cancellazione fallisce
     * @sideEffects elimina righe sincronizzate dalla tabella `diaries` entro i limiti indicati
     * @threadSafety sicura se invocata da coroutine; chiamata normalmente dentro transazione
     */
    @Query(
        """
        DELETE FROM diaries
        WHERE syncStatus = :syncedStatus
        AND latitude BETWEEN :minLatitude AND :maxLatitude
        AND longitude BETWEEN :minLongitude AND :maxLongitude
        """,
    )
    suspend fun deleteAllSyncedInBounds(
        syncedStatus: String,
        minLatitude: Double,
        maxLatitude: Double,
        minLongitude: Double,
        maxLongitude: Double,
    )

    /**
     * Aggiorna lo stato di sincronizzazione di un diario.
     *
     * La sync usa questo metodo dopo upload riuscito per trasformare un record pendente
     * in record sincronizzato senza riscrivere l'intera entity.
     *
     * @param id identificativo del diario da aggiornare
     * @param syncStatus nuovo stato operativo da salvare
     * @throws android.database.SQLException se l'aggiornamento fallisce
     * @sideEffects modifica il campo `syncStatus` del diario selezionato
     * @threadSafety sicura se invocata da coroutine
     */
    @Query("UPDATE diaries SET syncStatus = :syncStatus WHERE id = :id")
    suspend fun updateSyncStatus(id: String, syncStatus: String)
}
