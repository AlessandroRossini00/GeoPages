package it.unipi.a.rossini6.geopages.data.repository

import it.unipi.a.rossini6.geopages.data.local.dao.CommentDao
import it.unipi.a.rossini6.geopages.data.local.dao.DiaryDao
import it.unipi.a.rossini6.geopages.data.local.dao.DiaryPageDao
import it.unipi.a.rossini6.geopages.data.local.dao.FavoriteDao
import it.unipi.a.rossini6.geopages.data.local.SyncStatus
import it.unipi.a.rossini6.geopages.data.mapper.toDomain
import it.unipi.a.rossini6.geopages.data.mapper.toEntity
import it.unipi.a.rossini6.geopages.domain.model.Comment
import it.unipi.a.rossini6.geopages.domain.model.Diary
import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
import it.unipi.a.rossini6.geopages.domain.model.Favorite
import it.unipi.a.rossini6.geopages.domain.repository.CommentRepository
import it.unipi.a.rossini6.geopages.domain.repository.DiaryPageRepository
import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository
import it.unipi.a.rossini6.geopages.domain.repository.FavoriteRepository
import java.util.UUID
import kotlin.math.cos
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * Repository locale per diari, pagine, commenti e preferiti.
 *
 * Mantiene il dominio separato da Room e concentra qui le regole operative della
 * persistenza offline-first: i dati creati dall'utente entrano come `PENDING_*`,
 * mentre i dati arrivati dal remoto vengono salvati come `SYNCED`.
 *
 * @param diaryDao DAO Room per la tabella dei diari
 * @param diaryPageDao DAO Room per la timeline delle pagine
 * @param commentDao DAO Room per i commenti
 * @param favoriteDao DAO Room per preferiti e cancellazioni pendenti
 * @sideEffects può leggere e scrivere le tabelle Room attraverso le funzioni pubbliche
 * @threadSafety non mantiene stato mutabile proprio; concorrenza e transazioni sono delegate a Room
 */
class LocalDiaryRepository(
    private val diaryDao: DiaryDao,
    private val diaryPageDao: DiaryPageDao,
    private val commentDao: CommentDao,
    private val favoriteDao: FavoriteDao,
) : DiaryRepository,
    DiaryPageRepository,
    CommentRepository,
    FavoriteRepository {
    /**
     * Osserva tutti i diari locali disponibili per la mappa.
     *
     * Il valore è un `Flow` perché Room può notificare automaticamente la UI quando
     * una sync o una creazione locale modifica la tabella.
     *
     * @return stream di diari convertiti nel modello di dominio
     * @sideEffects nessuno
     * @threadSafety sicura; Room gestisce osservatori e invalidazioni del database
     */
    override fun getDiaries(): Flow<List<Diary>> =
        diaryDao.observeAll().map { diaries -> diaries.map { it.toDomain() } }

    /**
     * Osserva quanti record locali attendono sincronizzazione.
     *
     * La somma su più DAO permette alla UI di mostrare un solo indicatore senza conoscere
     * la struttura interna del database o i diversi tipi di contenuto sincronizzabile.
     *
     * @return stream con il numero complessivo di record non ancora `SYNCED`
     * @sideEffects nessuno
     * @threadSafety sicura; ogni conteggio è osservato tramite Room
     */
    override fun observePendingSyncCount(): Flow<Int> =
        combine(
            diaryDao.observePendingSyncCount(SyncStatus.SYNCED.name),
            diaryPageDao.observePendingSyncCount(SyncStatus.SYNCED.name),
            commentDao.observePendingSyncCount(SyncStatus.SYNCED.name),
            favoriteDao.observePendingSyncCount(SyncStatus.SYNCED.name),
        ) { diaryCount, pageCount, commentCount, favoriteCount ->
            diaryCount + pageCount + commentCount + favoriteCount
        }

    /**
     * Punto di estensione per refresh remoto nel repository locale.
     *
     * Nel repository puramente locale non esiste una sorgente esterna da interrogare:
     * l'implementazione vuota mantiene uniforme il contratto usato dai use case e dal
     * repository offline-first.
     *
     * @sideEffects nessuno
     * @threadSafety sicura; non accede a stato mutabile
     */
    override suspend fun refreshDiaries() = Unit

    /**
     * Punto di estensione per refresh remoto limitato a un'area geografica.
     *
     * I parametri restano nel contratto anche qui per permettere al repository
     * offline-first di sostituire l'implementazione locale senza cambiare i use case.
     *
     * @param latitude latitudine centrale dell'area
     * @param longitude longitudine centrale dell'area
     * @param radiusMeters raggio di interesse in metri
     * @sideEffects nessuno
     * @threadSafety sicura; non accede a stato mutabile
     */
    override suspend fun refreshNearbyDiaries(
        latitude: Double,
        longitude: Double,
        radiusMeters: Double,
    ) = Unit

    /**
     * Inserisce o aggiorna diari ricevuti dal remoto.
     *
     * I record vengono marcati `SYNCED` perché rappresentano lo stato già confermato dal
     * server. Questa funzione non elimina diari locali assenti dal remoto; per un refresh
     * autoritativo usare le varianti `replaceSynced...`.
     *
     * @param diaries diari remoti da salvare in Room
     * @throws android.database.SQLException se la scrittura locale fallisce
     * @sideEffects modifica la tabella locale dei diari
     * @threadSafety sicura se invocata da coroutine; Room serializza le scritture
     */
    suspend fun upsertDiariesFromRemote(diaries: List<Diary>) {
        diaryDao.upsertAll(diaries.map { it.toEntity(SyncStatus.SYNCED) })
    }

    /**
     * Sostituisce la fotografia locale dei diari sincronizzati.
     *
     * Solo i record già `SYNCED` sono candidati alla sostituzione: i diari creati offline
     * restano intatti per non perdere lavoro dell'utente prima dell'upload.
     *
     * @param diaries elenco autoritativo arrivato dal remoto
     * @throws android.database.SQLException se la transazione Room fallisce
     * @sideEffects aggiorna o rimuove diari locali già sincronizzati
     * @threadSafety sicura se invocata da coroutine; Room gestisce la transazione
     */
    suspend fun replaceSyncedDiariesFromRemote(diaries: List<Diary>) {
        diaryDao.replaceSyncedFromRemote(
            diaries = diaries.map { diary -> diary.toEntity(SyncStatus.SYNCED) },
            syncedStatus = SyncStatus.SYNCED.name,
        )
    }

    /**
     * Sostituisce i diari sincronizzati dentro un'area geografica.
     *
     * L'area viene trasformata in bounding box per delegare a SQLite un filtro economico.
     * Il controllo preciso della distanza resta nei livelli che applicano le regole
     * geografiche, mentre qui interessa limitare il refresh ai record plausibilmente vicini.
     *
     * @param diaries diari remoti da mantenere nell'area
     * @param latitude latitudine centrale della ricerca
     * @param longitude longitudine centrale della ricerca
     * @param radiusMeters raggio usato per calcolare la bounding box
     * @throws android.database.SQLException se la transazione Room fallisce
     * @sideEffects aggiorna o rimuove diari locali `SYNCED` nell'area indicata
     * @threadSafety sicura se invocata da coroutine; Room gestisce la transazione
     */
    suspend fun replaceSyncedNearbyDiariesFromRemote(
        diaries: List<Diary>,
        latitude: Double,
        longitude: Double,
        radiusMeters: Double,
    ) {
        val latitudeDelta = radiusMeters / METERS_PER_LATITUDE_DEGREE
        val longitudeDelta = radiusMeters / longitudeMetersPerDegree(latitude)
        diaryDao.replaceSyncedNearbyFromRemote(
            diaries = diaries.map { diary -> diary.toEntity(SyncStatus.SYNCED) },
            syncedStatus = SyncStatus.SYNCED.name,
            minLatitude = latitude - latitudeDelta,
            maxLatitude = latitude + latitudeDelta,
            minLongitude = longitude - longitudeDelta,
            maxLongitude = longitude + longitudeDelta,
        )
    }

    /**
     * Recupera un diario locale tramite id.
     *
     * @param id identificativo stabile del diario
     * @return diario locale, oppure `null` se non presente
     * @throws android.database.SQLException se la query locale fallisce
     * @sideEffects nessuno
     * @threadSafety sicura se invocata da coroutine
     */
    override suspend fun getDiaryById(id: String): Diary? =
        diaryDao.getById(id)?.toDomain()

    /**
     * Crea un diario locale in attesa di upload.
     *
     * La marcatura `PENDING_UPLOAD` è il punto chiave dell'offline-first: la UI vede subito
     * il diario, mentre la sync potrà caricarlo appena la rete sarà disponibile.
     *
     * @param diary diario validato dai use case e pronto per la persistenza
     * @throws android.database.SQLException se l'inserimento fallisce
     * @sideEffects inserisce un record nella tabella dei diari
     * @threadSafety sicura se invocata da coroutine; Room serializza la scrittura
     */
    override suspend fun createDiary(diary: Diary) {
        diaryDao.insert(diary.toEntity(SyncStatus.PENDING_UPLOAD))
    }

    /**
     * Marca un diario come sincronizzato dopo upload riuscito.
     *
     * @param id identificativo del diario confermato dal remoto
     * @throws android.database.SQLException se l'aggiornamento fallisce
     * @sideEffects aggiorna `syncStatus` del diario locale
     * @threadSafety sicura se invocata da coroutine
     */
    suspend fun markDiarySynced(id: String) {
        diaryDao.updateSyncStatus(id = id, syncStatus = SyncStatus.SYNCED.name)
    }

    /**
     * Salva la versione remota definitiva di un diario appena sincronizzato.
     *
     * Questa variante è utile quando l'upload modifica campi come URI dei media,
     * sostituendo valori locali con URL remoti già confermati.
     *
     * @param diary diario da salvare come `SYNCED`
     * @throws android.database.SQLException se l'upsert fallisce
     * @sideEffects aggiorna il record locale del diario
     * @threadSafety sicura se invocata da coroutine
     */
    suspend fun markDiarySynced(diary: Diary) {
        diaryDao.upsertAll(listOf(diary.toEntity(SyncStatus.SYNCED)))
    }

    /**
     * Restituisce i diari locali che devono ancora essere caricati.
     *
     * @return elenco dei diari con stato `PENDING_UPLOAD`
     * @throws android.database.SQLException se la query locale fallisce
     * @sideEffects nessuno
     * @threadSafety sicura se invocata da coroutine
     */
    suspend fun getPendingDiaries(): List<Diary> =
        diaryDao.getBySyncStatus(SyncStatus.PENDING_UPLOAD.name).map { it.toDomain() }

    /**
     * Restituisce tutti i diari salvati localmente.
     *
     * Viene usata dai processi di sync e da operazioni batch che non hanno bisogno di un
     * `Flow` osservabile.
     *
     * @return snapshot corrente dei diari locali
     * @throws android.database.SQLException se la query locale fallisce
     * @sideEffects nessuno
     * @threadSafety sicura se invocata da coroutine
     */
    suspend fun getLocalDiaries(): List<Diary> =
        diaryDao.getAll().map { it.toDomain() }

    /**
     * Osserva le pagine locali di un diario.
     *
     * La timeline resta reattiva perché Room emette una nuova lista dopo creazioni
     * locali, refresh remoti o completamento della sincronizzazione.
     *
     * @param diaryId identificativo del diario proprietario delle pagine
     * @return stream delle pagine del diario convertite nel modello di dominio
     * @sideEffects nessuno
     * @threadSafety sicura; Room gestisce osservatori e invalidazioni
     */
    override fun getDiaryPages(diaryId: String): Flow<List<DiaryPage>> =
        diaryPageDao.observeByDiaryId(diaryId).map { pages -> pages.map { it.toDomain() } }

    /**
     * Punto di estensione per refresh remoto delle pagine di un diario.
     *
     * L'implementazione locale è vuota perché non possiede una sorgente remota; il
     * repository offline-first usa lo stesso contratto per allineare Room da Supabase.
     *
     * @param diaryId identificativo del diario da aggiornare
     * @sideEffects nessuno
     * @threadSafety sicura; non accede a stato mutabile
     */
    override suspend fun refreshDiaryPages(diaryId: String) = Unit

    /**
     * Inserisce o aggiorna pagine ricevute dal remoto.
     *
     * Non rimuove pagine locali assenti dal payload: questa funzione serve a fondere dati
     * remoti incrementali senza toccare contenuti pendenti creati offline.
     *
     * @param pages pagine remote da salvare come `SYNCED`
     * @throws android.database.SQLException se l'upsert fallisce
     * @sideEffects modifica la tabella locale delle pagine
     * @threadSafety sicura se invocata da coroutine
     */
    suspend fun upsertDiaryPagesFromRemote(pages: List<DiaryPage>) {
        diaryPageDao.upsertAll(pages.map { it.toEntity(SyncStatus.SYNCED) })
    }

    /**
     * Sostituisce le pagine sincronizzate di un diario con lo stato remoto.
     *
     * I contenuti `PENDING_UPLOAD` restano esclusi dalla sostituzione per non eliminare
     * pagine create offline che il server non conosce ancora.
     *
     * @param diaryId diario di cui aggiornare la timeline sincronizzata
     * @param pages elenco remoto autoritativo per il diario
     * @throws android.database.SQLException se la transazione Room fallisce
     * @sideEffects aggiorna o rimuove pagine locali già sincronizzate
     * @threadSafety sicura se invocata da coroutine; Room gestisce la transazione
     */
    suspend fun replaceSyncedDiaryPagesFromRemote(diaryId: String, pages: List<DiaryPage>) {
        diaryPageDao.replaceSyncedByDiaryFromRemote(
            diaryId = diaryId,
            pages = pages.map { page -> page.toEntity(SyncStatus.SYNCED) },
            syncedStatus = SyncStatus.SYNCED.name,
        )
    }

    /**
     * Recupera una pagina locale tramite id.
     *
     * @param id identificativo stabile della pagina
     * @return pagina locale, oppure `null` se non presente
     * @throws android.database.SQLException se la query locale fallisce
     * @sideEffects nessuno
     * @threadSafety sicura se invocata da coroutine
     */
    override suspend fun getPageById(id: String): DiaryPage? =
        diaryPageDao.getById(id)?.toDomain()

    /**
     * Salva una nuova pagina locale in attesa di upload.
     *
     * Le regole "una pagina al giorno" e "utente vicino al diario" devono essere già
     * state verificate dai use case; qui si registra solo lo stato persistente.
     *
     * @param page pagina da inserire come `PENDING_UPLOAD`
     * @throws android.database.SQLException se l'inserimento fallisce
     * @sideEffects inserisce una pagina in Room
     * @threadSafety sicura se invocata da coroutine
     */
    override suspend fun addPage(page: DiaryPage) {
        diaryPageDao.insert(page.toEntity(SyncStatus.PENDING_UPLOAD))
    }

    /**
     * Marca una pagina come sincronizzata dopo upload riuscito.
     *
     * @param id identificativo della pagina confermata dal remoto
     * @throws android.database.SQLException se l'aggiornamento fallisce
     * @sideEffects aggiorna `syncStatus` della pagina locale
     * @threadSafety sicura se invocata da coroutine
     */
    suspend fun markPageSynced(id: String) {
        diaryPageDao.updateSyncStatus(id = id, syncStatus = SyncStatus.SYNCED.name)
    }

    /**
     * Salva la versione definitiva di una pagina appena sincronizzata.
     *
     * Serve quando la sync sostituisce URI locali di immagini o audio con riferimenti
     * remoti scaricabili dagli altri utenti.
     *
     * @param page pagina da salvare come `SYNCED`
     * @throws android.database.SQLException se l'upsert fallisce
     * @sideEffects aggiorna il record locale della pagina
     * @threadSafety sicura se invocata da coroutine
     */
    suspend fun markPageSynced(page: DiaryPage) {
        diaryPageDao.upsertAll(listOf(page.toEntity(SyncStatus.SYNCED)))
    }

    /**
     * Restituisce le pagine locali ancora da caricare.
     *
     * @return elenco delle pagine con stato `PENDING_UPLOAD`
     * @throws android.database.SQLException se la query locale fallisce
     * @sideEffects nessuno
     * @threadSafety sicura se invocata da coroutine
     */
    suspend fun getPendingPages(): List<DiaryPage> =
        diaryPageDao.getBySyncStatus(SyncStatus.PENDING_UPLOAD.name).map { it.toDomain() }

    /**
     * Verifica se un autore ha già scritto una pagina in una data per lo stesso diario.
     *
     * Il controllo replica a livello repository il vincolo di business usato dai use case,
     * permettendo alla UI di prevenire duplicati prima dell'inserimento.
     *
     * @param diaryId diario su cui controllare la regola
     * @param authorId autore della pagina
     * @param pageDate data normalizzata della pagina
     * @return `true` se esiste già una pagina per quella combinazione
     * @throws android.database.SQLException se la query locale fallisce
     * @sideEffects nessuno
     * @threadSafety sicura se invocata da coroutine
     */
    override suspend fun hasUserWrittenOnDate(
        diaryId: String,
        authorId: String,
        pageDate: String,
    ): Boolean =
        diaryPageDao.existsByDiaryAuthorAndDate(
            diaryId = diaryId,
            authorId = authorId,
            pageDate = pageDate,
        )

    /**
     * Osserva i commenti locali di una pagina.
     *
     * L'uso di `Flow` consente alla sezione commenti di aggiornarsi dopo inserimenti
     * locali o refresh remoti senza polling manuale.
     *
     * @param pageId pagina di cui osservare i commenti
     * @return stream di commenti convertiti nel modello di dominio
     * @sideEffects nessuno
     * @threadSafety sicura; Room gestisce osservatori e invalidazioni
     */
    override fun getPageComments(pageId: String): Flow<List<Comment>> =
        commentDao.observeByPageId(pageId).map { comments -> comments.map { it.toDomain() } }

    /**
     * Punto di estensione per refresh remoto dei commenti.
     *
     * Nel repository locale puro non effettua lavoro; il contratto resta condiviso con
     * l'implementazione offline-first che può interrogare Supabase.
     *
     * @param pageId pagina di cui aggiornare i commenti
     * @sideEffects nessuno
     * @threadSafety sicura; non accede a stato mutabile
     */
    override suspend fun refreshPageComments(pageId: String) = Unit

    /**
     * Inserisce o aggiorna commenti ricevuti dal remoto.
     *
     * È una fusione incrementale: non rimuove commenti locali assenti dal payload, così
     * eventuali commenti scritti offline non vengono persi prima dell'upload.
     *
     * @param comments commenti remoti da salvare come `SYNCED`
     * @throws android.database.SQLException se l'upsert fallisce
     * @sideEffects modifica la tabella locale dei commenti
     * @threadSafety sicura se invocata da coroutine
     */
    suspend fun upsertCommentsFromRemote(comments: List<Comment>) {
        commentDao.upsertAll(comments.map { it.toEntity(SyncStatus.SYNCED) })
    }

    /**
     * Sostituisce i commenti sincronizzati di una pagina con lo stato remoto.
     *
     * La sostituzione riguarda solo i record già sincronizzati: i commenti pendenti
     * restano locali finché la sync non li conferma.
     *
     * @param pageId pagina di cui aggiornare i commenti sincronizzati
     * @param comments elenco remoto autoritativo per la pagina
     * @throws android.database.SQLException se la transazione Room fallisce
     * @sideEffects aggiorna o rimuove commenti locali già sincronizzati
     * @threadSafety sicura se invocata da coroutine; Room gestisce la transazione
     */
    suspend fun replaceSyncedCommentsFromRemote(pageId: String, comments: List<Comment>) {
        commentDao.replaceSyncedByPageFromRemote(
            pageId = pageId,
            comments = comments.map { comment -> comment.toEntity(SyncStatus.SYNCED) },
            syncedStatus = SyncStatus.SYNCED.name,
        )
    }

    /**
     * Salva un nuovo commento locale in attesa di upload.
     *
     * L'utente vede immediatamente il commento perché la sorgente primaria della UI è
     * Room; la sincronizzazione remota avviene in un secondo momento.
     *
     * @param comment commento da inserire come `PENDING_UPLOAD`
     * @throws android.database.SQLException se l'inserimento fallisce
     * @sideEffects inserisce un commento in Room
     * @threadSafety sicura se invocata da coroutine
     */
    override suspend fun addComment(comment: Comment) {
        commentDao.insert(comment.toEntity(SyncStatus.PENDING_UPLOAD))
    }

    /**
     * Marca un commento come sincronizzato dopo upload riuscito.
     *
     * @param id identificativo del commento confermato dal remoto
     * @throws android.database.SQLException se l'aggiornamento fallisce
     * @sideEffects aggiorna `syncStatus` del commento locale
     * @threadSafety sicura se invocata da coroutine
     */
    suspend fun markCommentSynced(id: String) {
        commentDao.updateSyncStatus(id = id, syncStatus = SyncStatus.SYNCED.name)
    }

    /**
     * Restituisce i commenti locali ancora da caricare.
     *
     * @return elenco dei commenti con stato `PENDING_UPLOAD`
     * @throws android.database.SQLException se la query locale fallisce
     * @sideEffects nessuno
     * @threadSafety sicura se invocata da coroutine
     */
    suspend fun getPendingComments(): List<Comment> =
        commentDao.getBySyncStatus(SyncStatus.PENDING_UPLOAD.name).map { it.toDomain() }

    /**
     * Inverte lo stato preferito di una pagina per un utente.
     *
     * La rimozione è logica (`PENDING_DELETE`) invece che fisica, perché il server deve
     * ricevere l'evento di cancellazione quando l'app torna online. Se un preferito già
     * cancellato viene riattivato, viene riusato lo stesso id per rendere la sync idempotente.
     *
     * @param userId utente proprietario del preferito
     * @param pageId pagina da aggiungere o rimuovere dai preferiti
     * @return `true` se la pagina risulta preferita dopo l'operazione, `false` se rimossa
     * @throws android.database.SQLException se lettura o scrittura locale falliscono
     * @sideEffects inserisce, aggiorna o marca come cancellato un preferito locale
     * @threadSafety sicura se invocata da coroutine; Room serializza le scritture
     */
    override suspend fun toggleFavorite(userId: String, pageId: String): Boolean {
        val existingFavorite = favoriteDao.getByUserAndPage(userId = userId, pageId = pageId)
        return if (existingFavorite == null || existingFavorite.isDeleted) {
            val favorite = Favorite(
                id = existingFavorite?.id ?: UUID.randomUUID().toString(),
                userId = userId,
                pageId = pageId,
                createdAt = existingFavorite?.createdAt ?: System.currentTimeMillis(),
            )
            favoriteDao.upsertAll(
                listOf(
                    favorite.toEntity(
                        syncStatus = SyncStatus.PENDING_UPLOAD,
                        isDeleted = false,
                    ),
                ),
            )
            true
        } else {
            favoriteDao.markDeletedByUserAndPage(
                userId = userId,
                pageId = pageId,
                syncStatus = SyncStatus.PENDING_DELETE.name,
            )
            false
        }
    }

    /**
     * Osserva le pagine preferite attive di un utente.
     *
     * La query restituisce direttamente le pagine, non i record `Favorite`, perché la UI
     * dei preferiti deve mostrare contenuto consultabile e non dettagli di sincronizzazione.
     *
     * @param userId utente proprietario dei preferiti
     * @return stream delle pagine attualmente preferite
     * @sideEffects nessuno
     * @threadSafety sicura; Room gestisce osservatori e invalidazioni
     */
    override fun getFavoritePages(userId: String): Flow<List<DiaryPage>> =
        favoriteDao.observeFavoritePages(userId).map { pages -> pages.map { it.toDomain() } }

    /**
     * Punto di estensione per refresh remoto dei preferiti.
     *
     * Il repository locale non ha sorgente remota; il repository offline-first mantiene
     * lo stesso contratto e aggiorna Room quando Supabase è disponibile.
     *
     * @param userId utente di cui aggiornare i preferiti
     * @sideEffects nessuno
     * @threadSafety sicura; non accede a stato mutabile
     */
    override suspend fun refreshFavoritePages(userId: String) = Unit

    /**
     * Osserva i record preferito di un utente, inclusi i metadati di dominio.
     *
     * Questo metodo serve alla sincronizzazione, non alla UI: espone il modello `Favorite`
     * così la sync può distinguere upload, delete pending e record già confermati.
     *
     * @param userId utente proprietario dei preferiti
     * @return stream dei preferiti convertiti nel modello di dominio
     * @sideEffects nessuno
     * @threadSafety sicura; Room gestisce osservatori e invalidazioni
     */
    fun getFavorites(userId: String): Flow<List<Favorite>> =
        favoriteDao.observeByUser(userId).map { favorites -> favorites.map { it.toDomain() } }

    /**
     * Inserisce o aggiorna preferiti ricevuti dal remoto.
     *
     * I record vengono salvati come `SYNCED` perché rappresentano uno stato già accettato
     * dal server. Non cancella preferiti locali assenti dal payload.
     *
     * @param favorites preferiti remoti da salvare
     * @throws android.database.SQLException se l'upsert fallisce
     * @sideEffects modifica la tabella locale dei preferiti
     * @threadSafety sicura se invocata da coroutine
     */
    suspend fun upsertFavoritesFromRemote(favorites: List<Favorite>) {
        favoriteDao.upsertAll(favorites.map { it.toEntity(SyncStatus.SYNCED) })
    }

    /**
     * Sostituisce i preferiti sincronizzati attivi di un utente.
     *
     * Le cancellazioni pendenti restano locali finché non vengono confermate dal remoto;
     * altrimenti una refresh potrebbe riattivare preferiti che l'utente ha appena rimosso
     * offline.
     *
     * @param userId utente di cui aggiornare i preferiti sincronizzati
     * @param favorites elenco remoto autoritativo dei preferiti attivi
     * @throws android.database.SQLException se la transazione Room fallisce
     * @sideEffects aggiorna o rimuove preferiti locali già sincronizzati
     * @threadSafety sicura se invocata da coroutine; Room gestisce la transazione
     */
    suspend fun replaceSyncedFavoritesFromRemote(userId: String, favorites: List<Favorite>) {
        favoriteDao.replaceSyncedActiveFromRemote(
            userId = userId,
            favorites = favorites.map { it.toEntity(SyncStatus.SYNCED) },
            remotePageIds = favorites.map { favorite -> favorite.pageId },
            syncedStatus = SyncStatus.SYNCED.name,
        )
    }

    /**
     * Marca un preferito come sincronizzato dopo upload riuscito.
     *
     * @param id identificativo del preferito confermato dal remoto
     * @throws android.database.SQLException se l'aggiornamento fallisce
     * @sideEffects aggiorna `syncStatus` del preferito locale
     * @threadSafety sicura se invocata da coroutine
     */
    suspend fun markFavoriteSynced(id: String) {
        favoriteDao.updateSyncStatus(id = id, syncStatus = SyncStatus.SYNCED.name)
    }

    /**
     * Rimuove definitivamente un preferito locale dopo cancellazione remota riuscita.
     *
     * Questa operazione va usata solo dalla sync: durante l'interazione utente si preferisce
     * una cancellazione logica per non perdere l'evento da inviare a Supabase.
     *
     * @param userId utente proprietario del preferito
     * @param pageId pagina associata al preferito
     * @throws android.database.SQLException se la cancellazione locale fallisce
     * @sideEffects elimina fisicamente il record dalla tabella dei preferiti
     * @threadSafety sicura se invocata da coroutine
     */
    suspend fun hardDeleteFavorite(userId: String, pageId: String) {
        favoriteDao.hardDeleteByUserAndPage(userId = userId, pageId = pageId)
    }

    /**
     * Restituisce i preferiti locali ancora da caricare.
     *
     * @return elenco dei preferiti con stato `PENDING_UPLOAD`
     * @throws android.database.SQLException se la query locale fallisce
     * @sideEffects nessuno
     * @threadSafety sicura se invocata da coroutine
     */
    suspend fun getPendingFavoriteUploads(): List<Favorite> =
        favoriteDao.getBySyncStatus(SyncStatus.PENDING_UPLOAD.name).map { it.toDomain() }

    /**
     * Restituisce i preferiti locali da cancellare sul remoto.
     *
     * Separare upload e delete pending evita ambiguità nella sync e permette di trattare
     * la cancellazione come operazione idempotente.
     *
     * @return elenco dei preferiti con stato `PENDING_DELETE`
     * @throws android.database.SQLException se la query locale fallisce
     * @sideEffects nessuno
     * @threadSafety sicura se invocata da coroutine
     */
    suspend fun getPendingFavoriteDeletes(): List<Favorite> =
        favoriteDao.getBySyncStatus(SyncStatus.PENDING_DELETE.name).map { it.toDomain() }

    private companion object {
        /**
         * Media approssimativa usata per trasformare metri in gradi di latitudine.
         *
         * Serve solo a costruire una bounding box locale preliminare; le regole geografiche
         * precise restano nei livelli che usano `DistanceCalculator`.
         */
        const val METERS_PER_LATITUDE_DEGREE = 111_320.0

        /**
         * Calcola quanti metri corrispondono a un grado di longitudine alla latitudine indicata.
         *
         * La conversione dipende dal coseno della latitudine. Il limite minimo evita valori
         * troppo piccoli vicino ai poli, che renderebbero instabile il calcolo della bounding box.
         *
         * @param latitude latitudine del centro della ricerca
         * @return metri approssimativi per grado di longitudine, con minimo tecnico di `1.0`
         * @sideEffects nessuno
         * @threadSafety pura; non legge né modifica stato condiviso
         */
        fun longitudeMetersPerDegree(latitude: Double): Double {
            val radians = Math.toRadians(latitude)
            return (METERS_PER_LATITUDE_DEGREE * cos(radians)).coerceAtLeast(1.0)
        }
    }
}
