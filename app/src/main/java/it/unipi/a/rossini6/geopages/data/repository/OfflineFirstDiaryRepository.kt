package it.unipi.a.rossini6.geopages.data.repository

import android.util.Log
import it.unipi.a.rossini6.geopages.domain.model.Comment
import it.unipi.a.rossini6.geopages.domain.model.Diary
import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
import it.unipi.a.rossini6.geopages.domain.model.Favorite
import it.unipi.a.rossini6.geopages.domain.repository.CommentRepository
import it.unipi.a.rossini6.geopages.domain.repository.DiaryPageRepository
import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository
import it.unipi.a.rossini6.geopages.domain.repository.FavoriteRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/**
 * Facade offline-first per diari, pagine, commenti e preferiti.
 *
 * Il repository espone al dominio un'unica sorgente logica, ma internamente dà
 * priorità a Room: ogni scrittura viene confermata localmente prima del tentativo
 * remoto. Questo mantiene l'app utilizzabile anche senza rete e concentra qui la
 * politica di retry invece di distribuirla nei ViewModel.
 *
 * @param localRepository repository Room usato come sorgente primaria osservata dalla UI
 * @param remoteRepository adapter Supabase usato per refresh, upload e download media
 * @param requestSync callback che schedula una sincronizzazione differita dopo errori remoti
 * @sideEffects può scrivere su Room, avviare upload/download remoti e schedulare una sync differita
 * @threadSafety non mantiene stato mutabile proprio; consistenza delegata a Room, repository sottostanti e transazioni DAO
 */
class OfflineFirstDiaryRepository(
    private val localRepository: LocalDiaryRepository,
    private val remoteRepository: RemoteDiaryRepository,
    private val requestSync: () -> Unit = {},
) : DiaryRepository,
    DiaryPageRepository,
    CommentRepository,
    FavoriteRepository {
    /**
     * Osserva i diari locali.
     *
     * Contesto: la UI deve reagire immediatamente alla cache Room; il refresh
     * remoto viene eseguito da metodi separati per non bloccare il rendering.
     *
     * @return stream freddo con la lista di diari disponibili localmente
     * @throws RuntimeException se Room fallisce durante la raccolta del Flow
     * @sideEffects nessuno finché il Flow non viene raccolto
     * @threadSafety sicuro da esporre a più collector; Room gestisce le query
     */
    override fun getDiaries(): Flow<List<Diary>> =
        localRepository.getDiaries()

    /**
     * Osserva quanti record locali sono ancora da sincronizzare.
     *
     * Contesto: il valore alimenta indicatori UI e decisioni di sync senza
     * esporre ai layer superiori le singole tabelle Room coinvolte.
     *
     * @return stream con il conteggio aggregato di upload/delete pendenti
     * @throws RuntimeException se una query Room sottostante fallisce
     * @sideEffects nessuno
     * @threadSafety sicuro; il conteggio è prodotto da Flow Room combinati
     */
    override fun observePendingSyncCount(): Flow<Int> =
        localRepository.observePendingSyncCount()

    /**
     * Allinea la cache locale dei diari con lo stato remoto completo.
     *
     * Contesto: quando Supabase elimina record in cascata, un semplice upsert non
     * basta. Usiamo una replace dei soli record `SYNCED` per rimuovere dati remoti
     * spariti preservando contenuti locali ancora `PENDING_UPLOAD`.
     *
     * @return Unit
     * @throws Nothing le eccezioni vengono intercettate e loggate da [refreshBestEffort]
     * @sideEffects scarica dati remoti e modifica Room
     * @threadSafety sicuro se invocato più volte; la riconciliazione locale è
     * demandata a operazioni DAO transazionali.
     */
    override suspend fun refreshDiaries() {
        refreshBestEffort("diaries") {
            val diaries = remoteRepository.getDiaries()
            localRepository.replaceSyncedDiariesFromRemote(diaries)
        }
    }

    /**
     * Allinea la cache locale dei diari nell'area visibile/utile alla mappa.
     *
     * Contesto: scaricare tutto il dataset a ogni apertura mappa non scala. Il
     * filtro per bounding box più controllo distanza nel repository remoto riduce
     * traffico e mantiene Room coerente per l'area consultata dall'utente.
     *
     * @param latitude latitudine del centro di ricerca, normalmente posizione utente
     * @param longitude longitudine del centro di ricerca
     * @param radiusMeters raggio entro cui riconciliare i diari sincronizzati
     * @return Unit
     * @throws Nothing le eccezioni vengono intercettate e loggate da [refreshBestEffort]
     * @sideEffects scarica diari remoti e rimuove da Room i record `SYNCED`
     * assenti dal remoto in quell'area.
     * @threadSafety sicuro rispetto a invocazioni ripetute; eventuali scritture
     * concorrenti sono serializzate da Room.
     */
    override suspend fun refreshNearbyDiaries(
        latitude: Double,
        longitude: Double,
        radiusMeters: Double,
    ) {
        refreshBestEffort("nearby diaries") {
            val diaries = remoteRepository.getNearbyDiaries(
                latitude = latitude,
                longitude = longitude,
                radiusMeters = radiusMeters,
            )
            localRepository.replaceSyncedNearbyDiariesFromRemote(
                diaries = diaries,
                latitude = latitude,
                longitude = longitude,
                radiusMeters = radiusMeters,
            )
        }
    }

    /**
     * Recupera un diario preferendo la cache locale.
     *
     * Contesto: il dettaglio non deve attendere la rete se il diario è già in
     * Room. Il fallback remoto serve solo per deep link o navigazioni verso dati
     * non ancora materializzati localmente.
     *
     * @param id identificativo stabile del diario
     * @return diario locale o remoto; `null` se non esiste o il fallback remoto fallisce
     * @throws RuntimeException se la lettura Room iniziale fallisce
     * @sideEffects se il fallback remoto riesce, inserisce il diario in Room
     * @threadSafety sicuro; non conserva stato interno
     */
    override suspend fun getDiaryById(id: String): Diary? {
        val localDiary = localRepository.getDiaryById(id)
        if (localDiary != null) return localDiary

        // Fallback remoto solo se il dato non è ancora in Room. La UI resta
        // local-first e non aspetta il network quando il dato locale esiste.
        return runCatching {
            remoteRepository.getDiaryById(id)
        }.getOrNull()?.also { remoteDiary ->
            localRepository.upsertDiariesFromRemote(listOf(remoteDiary))
        }
    }

    /**
     * Crea un diario con commit locale immediato e sincronizzazione remota best-effort.
     *
     * Contesto: il diario nasce dalla posizione corrente e da una foto locale. La
     * scrittura su Room è la fonte di verità iniziale; l'upload remoto può fallire
     * senza annullare l'azione utente.
     *
     * @param diary modello già validato dai use case applicativi
     * @return Unit
     * @throws RuntimeException se il commit locale fallisce
     * @sideEffects inserisce in Room, tenta upload remoto di record/media e può
     * schedulare sync differita.
     * @threadSafety l'id UUID rende l'operazione idempotente lato retry remoto
     */
    override suspend fun createDiary(diary: Diary) {
        // Prima salva in Room: l'utente vede subito il dato anche offline.
        localRepository.createDiary(diary)
        runCatching {
            remoteRepository.upsertDiary(diary)
        }.onSuccess { syncedDiary ->
            // Dopo upload/sync aggiorniamo anche eventuali URI media normalizzati.
            localRepository.markDiarySynced(syncedDiary)
        }.onFailure {
            // Non falliamo l'azione utente: scheduliamo un retry con WorkManager.
            requestSync()
        }
    }

    /**
     * Osserva le pagine locali di un diario.
     *
     * Contesto: la timeline deve aggiornarsi appena Room cambia, inclusi contributi
     * creati offline e pagine scaricate in seguito dal remoto.
     *
     * @param diaryId diario proprietario della timeline
     * @return stream ordinato delle pagine locali
     * @throws RuntimeException se Room fallisce durante la raccolta del Flow
     * @sideEffects nessuno
     * @threadSafety sicuro; Room gestisce invalidazioni e query
     */
    override fun getDiaryPages(diaryId: String): Flow<List<DiaryPage>> =
        localRepository.getDiaryPages(diaryId)

    /**
     * Riconcilia le pagine locali di un diario con Supabase.
     *
     * Contesto: cancellazioni remote o cascade delete devono riflettersi in Room.
     * La replace riguarda solo pagine già `SYNCED`, così non perdiamo pagine
     * create offline e ancora in attesa di upload.
     *
     * @param diaryId diario di cui aggiornare la timeline
     * @return Unit
     * @throws Nothing le eccezioni vengono intercettate e loggate da [refreshBestEffort]
     * @sideEffects scarica pagine/media remoti e aggiorna Room
     * @threadSafety sicuro per retry; le delete locali avvengono in transazione DAO
     */
    override suspend fun refreshDiaryPages(diaryId: String) {
        refreshBestEffort("pages for diary $diaryId") {
            val pages = remoteRepository.getDiaryPages(diaryId)
            localRepository.replaceSyncedDiaryPagesFromRemote(diaryId = diaryId, pages = pages)
        }
    }

    /**
     * Recupera una pagina preferendo Room e usando Supabase come fallback.
     *
     * Contesto: PageDetail deve aprirsi anche offline se la pagina è già in cache.
     * Il fallback remoto è utile per pagine raggiunte da preferiti o dati remoti
     * non ancora sincronizzati nel diario.
     *
     * @param id identificativo stabile della pagina
     * @return pagina locale/remota o `null`
     * @throws RuntimeException se la lettura locale fallisce
     * @sideEffects se il fallback remoto riesce, salva la pagina in Room
     * @threadSafety sicuro; non muta stato del repository
     */
    override suspend fun getPageById(id: String): DiaryPage? {
        val localPage = localRepository.getPageById(id)
        if (localPage != null) return localPage

        return runCatching {
            remoteRepository.getPageById(id)
        }.getOrNull()?.also { remotePage ->
            localRepository.upsertDiaryPagesFromRemote(listOf(remotePage))
        }
    }

    /**
     * Aggiunge una pagina con commit locale immediato.
     *
     * Contesto: la regola "una pagina al giorno" viene applicata prima nei use
     * case; qui ci occupiamo solo della persistenza offline-first e del retry.
     *
     * @param page pagina già validata e pronta per Room/Supabase
     * @return Unit
     * @throws RuntimeException se l'inserimento locale fallisce, ad esempio per vincolo unico
     * @sideEffects scrive in Room, tenta upload remoto di pagina/media e può
     * schedulare sync.
     * @threadSafety l'id stabile e gli upsert remoti rendono i retry sicuri
     */
    override suspend fun addPage(page: DiaryPage) {
        // Stesso schema del diario: commit locale immediato, sync remota best-effort.
        localRepository.addPage(page)
        runCatching {
            remoteRepository.upsertPage(page)
        }.onSuccess { syncedPage ->
            localRepository.markPageSynced(syncedPage)
        }.onFailure {
            requestSync()
        }
    }

    /**
     * Verifica localmente se l'autore ha già scritto una pagina in quella data.
     *
     * Contesto: la regola deve funzionare offline; per questo la decisione si
     * basa su Room e sul vincolo unico locale, non su una chiamata remota.
     *
     * @param diaryId diario su cui applicare la regola
     * @param authorId autore della pagina
     * @param pageDate data normalizzata `yyyy-MM-dd`
     * @return `true` se esiste già una pagina locale per quella tripla
     * @throws RuntimeException se Room fallisce la query
     * @sideEffects nessuno
     * @threadSafety sicuro; query read-only
     */
    override suspend fun hasUserWrittenOnDate(
        diaryId: String,
        authorId: String,
        pageDate: String,
    ): Boolean =
        localRepository.hasUserWrittenOnDate(
            diaryId = diaryId,
            authorId = authorId,
            pageDate = pageDate,
        )

    /**
     * Osserva i commenti locali di una pagina.
     *
     * Contesto: i commenti devono apparire subito quando creati offline e poi
     * essere riconciliati quando torna la rete.
     *
     * @param pageId pagina a cui appartengono i commenti
     * @return stream dei commenti locali ordinati
     * @throws RuntimeException se Room fallisce durante la raccolta
     * @sideEffects nessuno
     * @threadSafety sicuro; Flow Room
     */
    override fun getPageComments(pageId: String): Flow<List<Comment>> =
        localRepository.getPageComments(pageId)

    /**
     * Riconcilia i commenti locali con quelli remoti per una pagina.
     *
     * Contesto: i commenti possono essere cancellati sul remoto. La replace dei
     * soli record `SYNCED` evita di eliminare commenti appena scritti offline.
     *
     * @param pageId pagina da riconciliare
     * @return Unit
     * @throws Nothing le eccezioni vengono intercettate e loggate da [refreshBestEffort]
     * @sideEffects aggiorna Room
     * @threadSafety sicuro; la riconciliazione locale è transazionale
     */
    override suspend fun refreshPageComments(pageId: String) {
        refreshBestEffort("comments for page $pageId") {
            val comments = remoteRepository.getPageComments(pageId)
            localRepository.replaceSyncedCommentsFromRemote(pageId = pageId, comments = comments)
        }
    }

    /**
     * Aggiunge un commento con scrittura locale immediata e sync remota best-effort.
     *
     * Contesto: commentare deve rimanere possibile anche offline; l'esito remoto
     * non deve bloccare la UI dopo il commit locale.
     *
     * @param comment commento già validato dal use case
     * @return Unit
     * @throws RuntimeException se Room non riesce a inserire il commento
     * @sideEffects scrive in Room, tenta upsert remoto e può schedulare sync
     * @threadSafety retry idempotente grazie all'id UUID
     */
    override suspend fun addComment(comment: Comment) {
        localRepository.addComment(comment)
        runCatching {
            remoteRepository.upsertComment(comment)
        }.onSuccess {
            localRepository.markCommentSynced(comment.id)
        }.onFailure {
            requestSync()
        }
    }

    /**
     * Inverte lo stato preferito di una pagina per un utente.
     *
     * Contesto: i preferiti usano soft delete locale per supportare rimozioni
     * offline. Il metodo calcola lo stato precedente prima del toggle per sapere
     * se deve inviare un delete remoto o solo lasciare un pending locale.
     *
     * @param userId utente proprietario del preferito
     * @param pageId pagina da aggiungere/rimuovere dai preferiti
     * @return `true` se dopo l'operazione la pagina è preferita
     * @throws RuntimeException se il toggle locale fallisce
     * @sideEffects modifica Room, tenta upsert/delete remoto e può schedulare sync
     * @threadSafety sicuro rispetto a retry; attenzione a invocazioni concorrenti
     * sullo stesso `(userId, pageId)` perché l'esito dipende dallo stato corrente.
     */
    override suspend fun toggleFavorite(userId: String, pageId: String): Boolean {
        val wasFavoriteBefore = localRepository.getFavorites(userId)
            .first()
            .any { favorite -> favorite.pageId == pageId }
        val isFavoriteNow = localRepository.toggleFavorite(userId = userId, pageId = pageId)

        runCatching {
            if (isFavoriteNow) {
                val favorite = localRepository.getFavorites(userId)
                    .first()
                    .firstOrNull { favorite -> favorite.pageId == pageId }
                if (favorite != null) {
                    remoteRepository.upsertFavorite(favorite)
                    localRepository.markFavoriteSynced(favorite.id)
                }
            } else if (wasFavoriteBefore) {
                remoteRepository.deleteFavorite(userId = userId, pageId = pageId)
                localRepository.hardDeleteFavorite(userId = userId, pageId = pageId)
            }
        }.onFailure {
            requestSync()
        }

        return isFavoriteNow
    }

    /**
     * Osserva le pagine preferite disponibili localmente.
     *
     * Contesto: la schermata preferiti deve restare consultabile offline; per
     * questo espone le pagine materializzate in Room, non una query remota.
     *
     * @param userId utente proprietario della lista preferiti
     * @return stream delle pagine marcate come preferite e non cancellate
     * @throws RuntimeException se Room fallisce durante la raccolta
     * @sideEffects nessuno
     * @threadSafety sicuro; query osservabile Room
     */
    override fun getFavoritePages(userId: String): Flow<List<DiaryPage>> =
        localRepository.getFavoritePages(userId)

    /**
     * Riconcilia preferiti remoti e materializza le pagine necessarie alla UI.
     *
     * Contesto: Supabase restituisce solo relazioni favorite->page. Per rendere
     * la lista utilizzabile offline scarichiamo anche pagine e diari collegati.
     *
     * @param userId utente di cui aggiornare i preferiti
     * @return Unit
     * @throws Nothing le eccezioni vengono intercettate e loggate da [refreshBestEffort]
     * @sideEffects scarica preferiti, pagine, diari e aggiorna Room
     * @threadSafety sicuro; replace dei preferiti attivi gestita dal DAO
     */
    override suspend fun refreshFavoritePages(userId: String) {
        refreshBestEffort("favorites for user $userId") {
            val favorites = remoteRepository.getFavorites(userId)
            // I preferiti remoti contengono gli id pagina: scarichiamo anche
            // pagine e diari necessari per poter renderizzare la lista offline.
            val pages = favorites
                .mapNotNull { favorite -> remoteRepository.getPageById(favorite.pageId) }
                .distinctBy { page -> page.id }
            val diaries = pages
                .mapNotNull { page -> remoteRepository.getDiaryById(page.diaryId) }
                .distinctBy { diary -> diary.id }

            localRepository.upsertDiariesFromRemote(diaries)
            localRepository.upsertDiaryPagesFromRemote(pages)
            localRepository.replaceSyncedFavoritesFromRemote(
                userId = userId,
                favorites = favorites,
            )
        }
    }

    /**
     * Esegue un refresh remoto senza propagare errori alla UI.
     *
     * I refresh servono a migliorare la cache, non a bloccare il flusso principale. Se
     * falliscono, l'app continua a mostrare Room e il problema resta tracciato nel log.
     *
     * @param label descrizione breve dell'operazione, usata nel log diagnostico
     * @param block operazione remota/locale da eseguire come best-effort
     * @sideEffects può eseguire il blocco e scrivere un warning nel log Android
     * @threadSafety sicura per chiamate concorrenti; non mantiene stato interno
     */
    private suspend fun refreshBestEffort(label: String, block: suspend () -> Unit) {
        runCatching {
            block()
        }.onFailure { error ->
            Log.w(TAG, "Background refresh failed: $label", error)
        }
    }

    private companion object {
        /**
         * Tag usato per loggare refresh remoti non bloccanti.
         *
         * È volutamente stabile e corto per rendere filtrabili i log Android durante debug
         * della sincronizzazione offline-first.
         */
        const val TAG = "OfflineFirstDiaryRepo"
    }
}
