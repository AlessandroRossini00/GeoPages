package it.unipi.a.rossini6.geopages.data.repository

import it.unipi.a.rossini6.geopages.data.mapper.toDomain
import it.unipi.a.rossini6.geopages.data.mapper.toDto
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabaseCommentService
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabaseDiaryService
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabaseFavoriteService
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabasePageService
import it.unipi.a.rossini6.geopages.data.remote.supabase.SupabaseStorageService
import it.unipi.a.rossini6.geopages.core.location.DistanceCalculator
import it.unipi.a.rossini6.geopages.domain.model.Comment
import it.unipi.a.rossini6.geopages.domain.model.Diary
import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
import it.unipi.a.rossini6.geopages.domain.model.Favorite
import kotlin.math.cos

/**
 * Adapter remoto per dati pubblici GeoPages.
 *
 * Questo repository non è la fonte osservata dalla UI: traduce Supabase/Storage
 * in modelli di dominio e normalizza i media remoti in file locali quando serve.
 * La scelta mantiene ViewModel e repository offline-first indipendenti da DTO,
 * bucket storage e URL pubblici.
 *
 * @param diaryService servizio PostgREST per la tabella remota dei diari
 * @param pageService servizio PostgREST per le pagine dei diari
 * @param commentService servizio PostgREST per i commenti
 * @param favoriteService servizio PostgREST per i preferiti
 * @param storageService servizio Storage responsabile della normalizzazione dei media
 * @sideEffects può effettuare query PostgREST, upload/download Storage e creare file di cache locale
 * @threadSafety stateless; la sicurezza delle chiamate concorrenti è demandata ai service Supabase e al filesystem dell'app
 */
class RemoteDiaryRepository(
    private val diaryService: SupabaseDiaryService,
    private val pageService: SupabasePageService,
    private val commentService: SupabaseCommentService,
    private val favoriteService: SupabaseFavoriteService,
    private val storageService: SupabaseStorageService,
) {
    /**
     * Scarica tutti i diari remoti disponibili.
     *
     * Contesto: usato dai refresh globali. Ogni cover remota viene convertita in
     * URI locale quando possibile, così la UI resta uniforme e non deve gestire URL.
     *
     * @return lista di diari di dominio con cover normalizzata per Android
     * @throws Exception se Supabase o il download media falliscono senza fallback interno
     * @sideEffects può popolare la cache immagini locale
     * @threadSafety sicura per chiamate concorrenti; il repository non mantiene stato mutabile
     */
    suspend fun getDiaries(): List<Diary> =
        diaryService.getDiaries().map { diary -> diary.toDomain().withLocalDiaryCover() }

    /**
     * Scarica i diari remoti entro un raggio geografico.
     *
     * Contesto: Supabase viene interrogato con un bounding box approssimato, poi
     * il filtro preciso in metri viene applicato in memoria. Questo evita funzioni
     * geospaziali remote nella prima versione mantenendo traffico ragionevole.
     *
     * @param latitude latitudine del centro ricerca
     * @param longitude longitudine del centro ricerca
     * @param radiusMeters raggio massimo in metri
     * @return diari entro il raggio, con cover locale quando disponibile
     * @throws Exception se la query remota fallisce
     * @sideEffects può scaricare cover nella cache locale
     * @threadSafety sicura per chiamate concorrenti; il repository non mantiene stato mutabile
     * @complexity O(n) sul numero di diari restituiti dal bounding box remoto
     */
    suspend fun getNearbyDiaries(
        latitude: Double,
        longitude: Double,
        radiusMeters: Double,
    ): List<Diary> {
        val latitudeDelta = radiusMeters / METERS_PER_LATITUDE_DEGREE
        val longitudeDelta = radiusMeters / longitudeMetersPerDegree(latitude)

        return diaryService.getDiariesInBounds(
            minLatitude = latitude - latitudeDelta,
            maxLatitude = latitude + latitudeDelta,
            minLongitude = longitude - longitudeDelta,
            maxLongitude = longitude + longitudeDelta,
        )
            .map { diary -> diary.toDomain() }
            .filter { diary ->
                DistanceCalculator.distanceMeters(
                    startLatitude = latitude,
                    startLongitude = longitude,
                    endLatitude = diary.latitude,
                    endLongitude = diary.longitude,
                ) <= radiusMeters
            }
            .map { diary -> diary.withLocalDiaryCover() }
    }

    /**
     * Recupera un diario remoto per id.
     *
     * Contesto: usato come fallback quando Room non ha ancora il dato.
     *
     * @param id identificativo del diario
     * @return diario remoto con cover locale, oppure `null` se assente
     * @throws Exception se Supabase fallisce
     * @sideEffects può scaricare la cover in cache locale
     * @threadSafety sicura per chiamate concorrenti; il repository non mantiene stato mutabile
     */
    suspend fun getDiaryById(id: String): Diary? =
        diaryService.getDiaryById(id)?.toDomain()?.withLocalDiaryCover()

    /**
     * Esegue upload media e upsert remoto di un diario.
     *
     * Contesto: il dominio conserva URI locali, mentre Supabase deve salvare URL
     * pubblici. Il metodo restituisce di nuovo un modello con URI locale per non
     * costringere la UI Android a caricare immagini da URL.
     *
     * @param diary diario con cover locale o già remota
     * @return diario sincronizzato, pronto per essere salvato in Room
     * @throws Exception se upload Storage o upsert PostgREST falliscono
     * @sideEffects scrive su Supabase Storage, tabella `diaries` e cache locale
     * @threadSafety sicura per diari diversi; sullo stesso diario i retry sono idempotenti grazie al path storage stabile
     */
    suspend fun upsertDiary(diary: Diary): Diary {
        val remoteCoverImageUrl = storageService.uploadDiaryCover(
            userId = diary.createdBy,
            diaryId = diary.id,
            coverImageUri = diary.coverImageUri,
        )
        // Sul remoto salviamo URL pubblici, mentre la UI Android preferisce URI locali.
        val remoteDiary = diary.copy(coverImageUri = remoteCoverImageUrl)
        diaryService.upsertDiary(
            remoteDiary.toDto(),
        )
        // Dopo upload riscarichiamo/normalizziamo in cache locale, così ImageView
        // continua a usare setImageURI senza dover gestire direttamente URL web.
        val localCoverImageUri = runCatching {
            storageService.downloadDiaryCover(
                diaryId = diary.id,
                coverImageUrl = remoteCoverImageUrl,
            )
        }.getOrDefault(diary.coverImageUri)
        return remoteDiary.copy(coverImageUri = localCoverImageUri)
    }

    /**
     * Scarica le pagine remote di un diario.
     *
     * Contesto: immagini e audio remoti vengono materializzati in cache locale per
     * mantenere semplice la riproduzione/visualizzazione nel layer UI.
     *
     * @param diaryId diario proprietario delle pagine
     * @return pagine di dominio con media locali quando disponibili
     * @throws Exception se la query remota fallisce
     * @sideEffects può scaricare immagini/audio in cache locale
     * @threadSafety sicura per chiamate concorrenti; il repository non mantiene stato mutabile
     */
    suspend fun getDiaryPages(diaryId: String): List<DiaryPage> =
        pageService.getPagesByDiaryId(diaryId).map { page -> page.toDomain().withLocalPageMedia() }

    /**
     * Recupera una pagina remota per id.
     *
     * Contesto: fallback per dettagli pagina o preferiti non ancora presenti in Room.
     *
     * @param id identificativo della pagina
     * @return pagina con media locali, oppure `null`
     * @throws Exception se Supabase fallisce
     * @sideEffects può popolare la cache media locale
     * @threadSafety sicura per chiamate concorrenti; il repository non mantiene stato mutabile
     */
    suspend fun getPageById(id: String): DiaryPage? =
        pageService.getPageById(id)?.toDomain()?.withLocalPageMedia()

    /**
     * Carica media pagina e salva la pagina remota.
     *
     * Contesto: immagine e audio nascono come URI locali. Sul remoto salviamo URL
     * pubblici, poi ritorniamo URI locali/cache per coerenza con Room e UI.
     *
     * @param page pagina da sincronizzare; media opzionali possono essere locali o remoti
     * @return pagina sincronizzata con media locali/cache
     * @throws Exception se upload media o upsert remoto falliscono
     * @sideEffects scrive su Storage, tabella `diary_pages` e cache locale
     * @threadSafety sicura per pagine diverse; sullo stesso pageId i retry riusano path media stabili
     */
    suspend fun upsertPage(page: DiaryPage): DiaryPage {
        val remoteImageUrl = page.imageUri?.let { imageUri ->
            storageService.uploadPageImage(
                userId = page.authorId,
                pageId = page.id,
                imageUri = imageUri,
            )
        }
        val remoteAudioUrl = page.audioUri?.let { audioUri ->
            storageService.uploadPageAudio(
                userId = page.authorId,
                pageId = page.id,
                audioUri = audioUri,
            )
        }
        val remotePage = page.copy(
            imageUri = remoteImageUrl,
            audioUri = remoteAudioUrl,
        )
        pageService.upsertPage(
            remotePage.toDto(),
        )
        // Anche per le pagine manteniamo URI locali quando possibile,
        // ma il DTO inviato a Supabase contiene URL remoti condivisibili.
        val localImageUri = remoteImageUrl?.let { imageUrl ->
            runCatching {
                storageService.downloadPageImage(
                    pageId = page.id,
                    imageUrl = imageUrl,
                )
            }.getOrDefault(page.imageUri ?: imageUrl)
        }
        val localAudioUri = remoteAudioUrl?.let { audioUrl ->
            runCatching {
                storageService.downloadPageAudio(
                    pageId = page.id,
                    audioUrl = audioUrl,
                )
            }.getOrDefault(page.audioUri ?: audioUrl)
        }
        return remotePage.copy(
            imageUri = localImageUri,
            audioUri = localAudioUri,
        )
    }

    /**
     * Scarica i commenti remoti di una pagina.
     *
     * Contesto: il repository offline-first decide poi se sostituire i record
     * sincronizzati locali, preservando eventuali commenti pending.
     *
     * @param pageId pagina di cui leggere i commenti
     * @return commenti remoti convertiti nel modello di dominio
     * @throws Exception se Supabase fallisce
     * @sideEffects nessuno locale; effettua una lettura PostgREST remota
     * @threadSafety sicura per chiamate concorrenti; il repository non mantiene stato mutabile
     */
    suspend fun getPageComments(pageId: String): List<Comment> =
        commentService.getCommentsByPageId(pageId).map { comment -> comment.toDomain() }

    /**
     * Esegue upsert remoto di un commento.
     *
     * Contesto: l'id è generato localmente per rendere sicuri i retry dopo periodi
     * offline; Supabase riceve sempre lo stesso identificativo.
     *
     * @param comment commento da creare o aggiornare sul remoto
     * @return Unit
     * @throws Exception se l'upsert remoto fallisce
     * @sideEffects modifica la tabella remota `comments`
     * @threadSafety sicura per commenti diversi; sullo stesso id prevale l'ultimo upsert accettato da Supabase
     */
    suspend fun upsertComment(comment: Comment) {
        commentService.upsertComment(comment.toDto())
    }

    /**
     * Scarica i preferiti remoti di un utente.
     *
     * Contesto: restituisce solo le relazioni favorite; la materializzazione delle
     * pagine preferite resta responsabilità dell'orchestratore offline-first.
     *
     * @param userId utente proprietario dei preferiti
     * @return relazioni favorite presenti su Supabase
     * @throws Exception se Supabase fallisce
     * @sideEffects nessuno locale; effettua una lettura PostgREST remota
     * @threadSafety sicura per chiamate concorrenti; il repository non mantiene stato mutabile
     */
    suspend fun getFavorites(userId: String): List<Favorite> =
        favoriteService.getFavoritesByUserId(userId).map { favorite -> favorite.toDomain() }

    /**
     * Esegue upsert remoto di un preferito.
     *
     * Contesto: usato sia per creazioni online sia per replay di pending upload.
     *
     * @param favorite relazione utente-pagina da rendere persistente sul remoto
     * @return Unit
     * @throws Exception se Supabase rifiuta o non raggiunge l'upsert
     * @sideEffects modifica la tabella remota `favorites`
     * @threadSafety sicura per preferiti diversi; sulla stessa relazione prevale l'ultimo upsert accettato da Supabase
     */
    suspend fun upsertFavorite(favorite: Favorite) {
        favoriteService.upsertFavorite(favorite.toDto())
    }

    /**
     * Elimina da Supabase un preferito identificato dalla coppia utente-pagina.
     *
     * Contesto: localmente le delete possono essere pendenti; sul remoto il dato
     * viene rimosso fisicamente perché il record non contiene payload da conservare.
     *
     * @param userId utente proprietario del preferito
     * @param pageId pagina rimossa dai preferiti
     * @return Unit
     * @throws Exception se la delete remota fallisce
     * @sideEffects modifica la tabella remota `favorites`
     * @threadSafety sicura per relazioni diverse; sulla stessa relazione prevale l'ultima operazione accettata da Supabase
     */
    suspend fun deleteFavorite(userId: String, pageId: String) {
        favoriteService.deleteFavorite(userId = userId, pageId = pageId)
    }

    /**
     * Converte la cover di un diario remoto in un URI locale quando possibile.
     *
     * La UI Android lavora meglio con URI locali/FileProvider; se il download fallisce,
     * viene preservato il valore originale per non perdere comunque il riferimento remoto.
     *
     * @receiver diario con cover locale o remota
     * @return diario con cover normalizzata verso la cache locale quando disponibile
     * @sideEffects può scaricare la cover nella cache immagini dell'app
     * @threadSafety sicura per diari diversi; sullo stesso diario può vincere l'ultima scrittura cache
     */
    private suspend fun Diary.withLocalDiaryCover(): Diary {
        val localCoverImageUri = runCatching {
            storageService.downloadDiaryCover(
                diaryId = id,
                coverImageUrl = coverImageUri,
            )
        }.getOrDefault(coverImageUri)
        return copy(coverImageUri = localCoverImageUri)
    }

    /**
     * Converte media remoti di una pagina in URI locali quando possibile.
     *
     * Immagini e audio restano opzionali e opachi per il dominio. Se un download fallisce,
     * il riferimento remoto originale viene mantenuto per evitare di perdere il media.
     *
     * @receiver pagina con media locali o remoti
     * @return pagina con media normalizzati verso la cache locale quando disponibili
     * @sideEffects può scaricare immagine e audio nella cache privata dell'app
     * @threadSafety sicura per pagine diverse; sullo stesso file può vincere l'ultima scrittura cache
     */
    private suspend fun DiaryPage.withLocalPageMedia(): DiaryPage {
        val localImageUri = imageUri?.let { remoteImageUri ->
            runCatching {
                storageService.downloadPageImage(
                    pageId = id,
                    imageUrl = remoteImageUri,
                )
            }.getOrDefault(remoteImageUri)
        }
        val localAudioUri = audioUri?.let { remoteAudioUri ->
            runCatching {
                storageService.downloadPageAudio(
                    pageId = id,
                    audioUrl = remoteAudioUri,
                )
            }.getOrDefault(remoteAudioUri)
        }
        return copy(
            imageUri = localImageUri,
            audioUri = localAudioUri,
        )
    }

    /**
     * Calcola quanti metri corrispondono a un grado di longitudine alla latitudine indicata.
     *
     * Il valore serve a costruire bounding box remote economiche prima del filtro preciso
     * con `DistanceCalculator`. Il minimo evita divisioni instabili vicino ai poli.
     *
     * @param latitude latitudine del centro della ricerca
     * @return metri approssimativi per grado di longitudine, mai inferiori al minimo tecnico
     * @sideEffects nessuno
     * @threadSafety pura; non legge né modifica stato condiviso
     */
    private fun longitudeMetersPerDegree(latitude: Double): Double {
        val meters = METERS_PER_LATITUDE_DEGREE * cos(Math.toRadians(latitude))
        return meters.coerceAtLeast(MIN_LONGITUDE_METERS_PER_DEGREE)
    }

    private companion object {
        /**
         * Media approssimativa usata per convertire metri in gradi di latitudine.
         *
         * È sufficiente per calcolare una bounding box preliminare: il filtro geografico
         * esatto viene applicato dopo con `DistanceCalculator`.
         */
        const val METERS_PER_LATITUDE_DEGREE = 111_320.0

        /**
         * Limite inferiore per evitare divisioni instabili vicino ai poli.
         *
         * Senza questo guardrail, il coseno della latitudine potrebbe produrre valori troppo
         * piccoli per costruire una bounding box numericamente utile.
         */
        const val MIN_LONGITUDE_METERS_PER_DEGREE = 1.0
    }
}
