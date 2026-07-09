package it.unipi.a.rossini6.geopages.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import it.unipi.a.rossini6.geopages.data.local.entity.DiaryPageEntity
import kotlinx.coroutines.flow.Flow

/**
 * DAO Room per la timeline locale delle pagine dei diari.
 *
 * Le pagine sono il contenuto principale del diario e partecipano alla sincronizzazione
 * offline-first. Per questo il DAO separa le letture osservabili usate dalla UI dalle
 * query operative usate dalla sync, preservando sempre i record non ancora caricati.
 */
@Dao
interface DiaryPageDao {
    /**
     * Osserva la timeline locale di un diario.
     *
     * L'ordinamento crescente mantiene la lettura cronologica del diario: le pagine più
     * vecchie restano sopra e le nuove contribuzioni si aggiungono in fondo alla timeline.
     *
     * @param diaryId identificativo del diario di cui osservare le pagine
     * @return stream delle pagine locali ordinate per data di creazione crescente
     * @throws android.database.SQLException se Room non riesce a osservare la tabella
     * @sideEffects nessuno
     * @threadSafety sicura; Room gestisce invalidazioni e osservatori
     */
    @Query("SELECT * FROM diary_pages WHERE diaryId = :diaryId ORDER BY createdAt ASC")
    fun observeByDiaryId(diaryId: String): Flow<List<DiaryPageEntity>>

    /**
     * Recupera una pagina locale tramite identificativo stabile.
     *
     * L'id viene generato lato app per poter creare pagine offline e riutilizzare lo stesso
     * identificativo durante l'upload remoto.
     *
     * @param id identificativo univoco della pagina
     * @return pagina locale, oppure `null` se non esiste
     * @throws android.database.SQLException se la query locale fallisce
     * @sideEffects nessuno
     * @threadSafety sicura se invocata da coroutine
     */
    @Query("SELECT * FROM diary_pages WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DiaryPageEntity?

    /**
     * Recupera le pagine con uno specifico stato di sincronizzazione.
     *
     * La sync usa questa query per caricare prima le pagine create da più tempo, riducendo
     * il rischio che contributi vecchi restino pendenti mentre arrivano contenuti nuovi.
     *
     * @param syncStatus stato operativo da cercare, ad esempio `PENDING_UPLOAD`
     * @return snapshot delle pagine che corrispondono allo stato richiesto
     * @throws android.database.SQLException se la query locale fallisce
     * @sideEffects nessuno
     * @threadSafety sicura se invocata da coroutine
     */
    @Query("SELECT * FROM diary_pages WHERE syncStatus = :syncStatus ORDER BY createdAt ASC")
    suspend fun getBySyncStatus(syncStatus: String): List<DiaryPageEntity>

    /**
     * Osserva quante pagine non sono ancora allineate con il remoto.
     *
     * Il conteggio permette a UI o worker di conoscere lo stato della sync senza caricare
     * l'intera timeline dei diari.
     *
     * @param syncedStatus valore che rappresenta i record già sincronizzati
     * @return stream con il numero di pagine pendenti o in stato operativo diverso da `SYNCED`
     * @throws android.database.SQLException se Room non riesce a osservare la tabella
     * @sideEffects nessuno
     * @threadSafety sicura; Room gestisce invalidazioni e osservatori
     */
    @Query("SELECT COUNT(*) FROM diary_pages WHERE syncStatus != :syncedStatus")
    fun observePendingSyncCount(syncedStatus: String): Flow<Int>

    /**
     * Verifica se un autore ha già scritto una pagina in una data per lo stesso diario.
     *
     * La regola "una pagina al giorno per diario" viene applicata nei use case, ma questa
     * query mantiene il controllo vicino al dato e permette di prevenire duplicati prima
     * dell'inserimento.
     *
     * @param diaryId diario su cui controllare la regola
     * @param authorId autore della pagina
     * @param pageDate data normalizzata della pagina
     * @return `true` se esiste già una pagina per quella combinazione
     * @throws android.database.SQLException se la query locale fallisce
     * @sideEffects nessuno
     * @threadSafety sicura se invocata da coroutine
     */
    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM diary_pages
            WHERE diaryId = :diaryId AND authorId = :authorId AND pageDate = :pageDate
        )
        """,
    )
    suspend fun existsByDiaryAuthorAndDate(diaryId: String, authorId: String, pageDate: String): Boolean

    /**
     * Inserisce una nuova pagina locale.
     *
     * `ABORT` è intenzionale: una collisione su id o vincoli unici deve emergere come
     * errore, perché sovrascrivere una pagina potrebbe nascondere una violazione delle
     * regole applicative.
     *
     * @param page entity già validata e pronta per la persistenza
     * @throws android.database.SQLException se l'inserimento fallisce o viola vincoli locali
     * @sideEffects aggiunge una riga alla tabella `diary_pages`
     * @threadSafety sicura se invocata da coroutine; Room serializza la scrittura
     */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(page: DiaryPageEntity)

    /**
     * Inserisce o aggiorna un insieme di pagine.
     *
     * Viene usata dai refresh remoti e dalla sync perché una pagina può tornare dal server
     * con campi normalizzati, ad esempio URL remoti per immagine o audio.
     *
     * @param pages entity da fondere nella tabella locale
     * @throws android.database.SQLException se l'upsert fallisce
     * @sideEffects inserisce o aggiorna righe nella tabella `diary_pages`
     * @threadSafety sicura se invocata da coroutine; Room serializza le scritture
     */
    @Upsert
    suspend fun upsertAll(pages: List<DiaryPageEntity>)

    /**
     * Sostituisce le pagine sincronizzate di un diario con lo stato arrivato dal remoto.
     *
     * La transazione rende atomica la sequenza upsert + cancellazione dei record non più
     * presenti. La cancellazione riguarda solo le pagine già sincronizzate: eventuali
     * pagine create offline per lo stesso diario restano nel database finché la sync non
     * le carica.
     *
     * @param diaryId diario di cui allineare la timeline sincronizzata
     * @param pages pagine remote da salvare come fotografia autoritativa del diario
     * @param syncedStatus valore che identifica i record già allineati e quindi cancellabili
     * @throws android.database.SQLException se una query della transazione fallisce
     * @sideEffects inserisce, aggiorna o elimina pagine locali già sincronizzate
     * @threadSafety sicura se invocata da coroutine; Room esegue il blocco in transazione
     */
    @Transaction
    suspend fun replaceSyncedByDiaryFromRemote(
        diaryId: String,
        pages: List<DiaryPageEntity>,
        syncedStatus: String,
    ) {
        upsertAll(pages)
        if (pages.isEmpty()) {
            deleteAllSyncedByDiary(diaryId = diaryId, syncedStatus = syncedStatus)
        } else {
            deleteSyncedByDiaryMissingFromRemote(
                diaryId = diaryId,
                remoteIds = pages.map { page -> page.id },
                syncedStatus = syncedStatus,
            )
        }
    }

    /**
     * Elimina le pagine sincronizzate che non esistono più nella timeline remota.
     *
     * Dopo l'upsert delle pagine ricevute dal server, questa query rimuove solo i record
     * `SYNCED` assenti da `remoteIds`, preservando pagine locali ancora pendenti.
     *
     * @param diaryId diario a cui limitare la cancellazione
     * @param remoteIds identificativi delle pagine ancora presenti sul remoto
     * @param syncedStatus valore che identifica i record cancellabili perché già sincronizzati
     * @throws android.database.SQLException se la cancellazione fallisce
     * @sideEffects elimina righe dalla tabella `diary_pages`
     * @threadSafety sicura se invocata da coroutine; chiamata normalmente dentro transazione
     */
    @Query(
        """
        DELETE FROM diary_pages
        WHERE diaryId = :diaryId
        AND syncStatus = :syncedStatus
        AND id NOT IN (:remoteIds)
        """,
    )
    suspend fun deleteSyncedByDiaryMissingFromRemote(
        diaryId: String,
        remoteIds: List<String>,
        syncedStatus: String,
    )

    /**
     * Elimina tutte le pagine sincronizzate di un diario.
     *
     * Viene usata quando il remoto restituisce una timeline vuota per il diario. Le pagine
     * pendenti non vengono toccate perché rappresentano contributi locali non ancora
     * osservati dal server.
     *
     * @param diaryId diario di cui cancellare la cache sincronizzata
     * @param syncedStatus valore che identifica i record cancellabili perché già sincronizzati
     * @throws android.database.SQLException se la cancellazione fallisce
     * @sideEffects elimina righe dalla tabella `diary_pages`
     * @threadSafety sicura se invocata da coroutine; chiamata normalmente dentro transazione
     */
    @Query(
        """
        DELETE FROM diary_pages
        WHERE diaryId = :diaryId
        AND syncStatus = :syncedStatus
        """,
    )
    suspend fun deleteAllSyncedByDiary(diaryId: String, syncedStatus: String)

    /**
     * Aggiorna lo stato di sincronizzazione di una pagina.
     *
     * La sync usa questo metodo dopo upload riuscito per confermare una pagina senza
     * riscrivere l'intera entity.
     *
     * @param id identificativo della pagina da aggiornare
     * @param syncStatus nuovo stato operativo da salvare
     * @throws android.database.SQLException se l'aggiornamento fallisce
     * @sideEffects modifica il campo `syncStatus` della pagina selezionata
     * @threadSafety sicura se invocata da coroutine
     */
    @Query("UPDATE diary_pages SET syncStatus = :syncStatus WHERE id = :id")
    suspend fun updateSyncStatus(id: String, syncStatus: String)
}
