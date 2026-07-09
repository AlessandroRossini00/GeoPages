package it.unipi.a.rossini6.geopages.ui.pagedetail

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.unipi.a.rossini6.geopages.core.utils.DateUtils
import it.unipi.a.rossini6.geopages.core.utils.IdGenerator
import it.unipi.a.rossini6.geopages.domain.model.Comment
import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
import it.unipi.a.rossini6.geopages.domain.model.UserProfile
import it.unipi.a.rossini6.geopages.domain.usecase.auth.GetOrCreateLocalUserUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.GetUserProfileByIdUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.comment.AddCommentUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.comment.GetPageCommentsUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.comment.RefreshPageCommentsUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.favorite.GetFavoritePagesUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.favorite.RefreshFavoritePagesUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.favorite.ToggleFavoriteUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.page.GetDiaryPageByIdUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.sync.ObserveSyncStatusUseCase
import it.unipi.a.rossini6.geopages.ui.common.UiEvent
import it.unipi.a.rossini6.geopages.ui.common.SyncStatusUiModel
import it.unipi.a.rossini6.geopages.ui.common.toUiModel
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * ViewModel del dettaglio pagina.
 *
 * Coordina caricamento pagina, commenti, preferiti, profili autore e stato sync. Il Fragment
 * resta responsabile solo di binding XML/Compose, audio e interazioni Android.
 *
 * @param pageId identificativo pagina ricevuto dalla Navigation
 * @param getOrCreateLocalUser use case per garantire l'utente autore dei commenti/preferiti
 * @param getUserProfileById use case per mostrare nomi autore leggibili
 * @param getDiaryPageById use case per caricare il contenuto pagina
 * @param getPageComments use case per osservare i commenti locali
 * @param refreshPageComments use case per aggiornare i commenti dalla sorgente remota
 * @param addComment use case per salvare un nuovo commento
 * @param getFavoritePages use case per osservare le pagine preferite dell'utente
 * @param refreshFavoritePages use case per aggiornare i preferiti dalla sorgente remota
 * @param toggleFavorite use case per aggiungere o rimuovere la pagina dai preferiti
 * @param observeSyncStatus use case per esporre lo stato offline-first alla UI
 * @sideEffects aggiorna LiveData, avvia refresh remoti best-effort ed emette eventi UI
 * @threadSafety le mutazioni avvengono nel `viewModelScope`; osservare da lifecycle owner UI
 */
class PageDetailViewModel(
    private val pageId: String?,
    private val getOrCreateLocalUser: GetOrCreateLocalUserUseCase,
    private val getUserProfileById: GetUserProfileByIdUseCase,
    private val getDiaryPageById: GetDiaryPageByIdUseCase,
    private val getPageComments: GetPageCommentsUseCase,
    private val refreshPageComments: RefreshPageCommentsUseCase,
    private val addComment: AddCommentUseCase,
    private val getFavoritePages: GetFavoritePagesUseCase,
    private val refreshFavoritePages: RefreshFavoritePagesUseCase,
    private val toggleFavorite: ToggleFavoriteUseCase,
    private val observeSyncStatus: ObserveSyncStatusUseCase,
) : ViewModel() {

    private var page: DiaryPage? = null
    private var user: UserProfile? = null
    private val userDisplayNames = mutableMapOf<String, String>()
    private val isRefreshingRemote = MutableStateFlow(false)

    private val _uiState = MutableLiveData(PageDetailUiState(isLoading = true))
    val uiState: LiveData<PageDetailUiState> = _uiState

    private val _events = MutableSharedFlow<UiEvent>()
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    init {
        loadPage()
    }

    /**
     * Aggiorna il testo temporaneo del commento.
     *
     * Manteniamo il draft nello stato per conservare l'input durante refresh di commenti,
     * preferiti o sync status.
     *
     * @param text testo corrente inserito dall'utente
     * @sideEffects aggiorna lo stato UI e pulisce eventuali errori precedenti
     * @threadSafety chiamare dal main thread UI
     */
    fun onCommentDraftChanged(text: String) {
        _uiState.value = currentState().copy(commentDraft = text, errorMessage = null)
    }

    /**
     * Salva un nuovo commento sulla pagina corrente.
     *
     * Il testo viene validato nel ViewModel perché la regola appartiene al flusso di
     * inserimento commento, non al componente grafico dell'input.
     *
     * @sideEffects può inserire un commento, aggiornare stato di submit ed emettere messaggi
     * @threadSafety chiamare dal main thread UI
     */
    fun addComment() {
        val state = currentState()
        val currentPage = page
        val currentUser = user

        if (state.isSubmitting || state.commentDraft.isBlank()) return
        if (currentPage == null || currentUser == null) {
            _uiState.value = state.copy(errorMessage = "Pagina non disponibile.")
            return
        }

        viewModelScope.launch {
            _uiState.value = currentState().copy(isSubmitting = true, errorMessage = null)

            try {
                val wasAdded = addComment(
                    Comment(
                        id = IdGenerator.generateId(),
                        pageId = currentPage.id,
                        authorId = currentUser.id,
                        text = state.commentDraft.trim(),
                        createdAt = System.currentTimeMillis(),
                    ),
                )

                _uiState.value = currentState().copy(
                    isSubmitting = false,
                    commentDraft = if (wasAdded) "" else currentState().commentDraft,
                    errorMessage = if (wasAdded) null else "Scrivi un commento prima di aggiungerlo.",
                )
            } catch (error: Exception) {
                _uiState.value = currentState().copy(
                    isSubmitting = false,
                )
                _events.emit(
                    UiEvent.ShowMessage(
                        error.message ?: "Errore durante il salvataggio del commento.",
                    ),
                )
            }
        }
    }

    /**
     * Inverte lo stato preferito della pagina corrente.
     *
     * Il use case gestisce la semantica offline-first del preferito; il ViewModel espone solo
     * lo stato di submit per evitare interazioni duplicate mentre l'operazione è in corso.
     *
     * @sideEffects può creare, riattivare o marcare come rimosso un preferito
     * @threadSafety chiamare dal main thread UI
     */
    fun toggleFavorite() {
        val currentPage = page
        val currentUser = user

        if (currentPage == null || currentUser == null || currentState().isSubmitting) return

        viewModelScope.launch {
            _uiState.value = currentState().copy(isSubmitting = true, errorMessage = null)

            try {
                toggleFavorite(userId = currentUser.id, pageId = currentPage.id)
                _uiState.value = currentState().copy(isSubmitting = false)
            } catch (error: Exception) {
                _uiState.value = currentState().copy(
                    isSubmitting = false,
                )
                _events.emit(
                    UiEvent.ShowMessage(
                        error.message ?: "Errore durante l'aggiornamento dei preferiti.",
                    ),
                )
            }
        }
    }

    /**
     * Aggiorna commenti e preferiti dalla sorgente remota.
     *
     * Il refresh è best-effort: la pagina resta leggibile usando i dati locali anche quando
     * la rete o la sessione remota non sono disponibili.
     *
     * @sideEffects può aggiornare cache locale di commenti/preferiti e stato sync
     * @threadSafety chiamare dal main thread UI
     */
    fun refreshRemoteData() {
        val currentPage = page ?: return
        val currentUser = user ?: return

        refreshRemoteData(
            pageId = currentPage.id,
            userId = currentUser.id,
        )
    }

    /**
     * Carica la pagina e avvia l'osservazione combinata di commenti, preferiti e sync.
     *
     * Dopo il primo caricamento del contenuto, commenti e preferiti restano reattivi tramite
     * Flow: modifiche locali o refresh remoti aggiornano lo stato senza ricreare la schermata.
     *
     * @sideEffects aggiorna LiveData, salva riferimenti a pagina/utente e può avviare refresh remoto
     * @threadSafety chiamata dal `viewModelScope`
     */
    private fun loadPage() {
        viewModelScope.launch {
            if (pageId.isNullOrBlank()) {
                _uiState.value = PageDetailUiState(errorMessage = "Pagina non trovata.")
                return@launch
            }

            try {
                val loadedUser = getOrCreateLocalUser()
                val loadedPage = getDiaryPageById(pageId)

                if (loadedPage == null) {
                    _uiState.value = PageDetailUiState(errorMessage = "Pagina non trovata.")
                    return@launch
                }

                user = loadedUser
                page = loadedPage

                refreshRemoteData()

                val commentsFlow = getPageComments(loadedPage.id)
                val favoriteFlow = getFavoritePages(loadedUser.id)
                    .map { pages -> pages.any { it.id == loadedPage.id } }

                combine(
                    commentsFlow,
                    favoriteFlow,
                    observeSyncStatus(isRefreshingRemote),
                ) { comments, isFavorite, syncStatus ->
                    Triple(comments, isFavorite, syncStatus.toUiModel())
                }
                    .catch { error ->
                        _uiState.value = loadedPage.toUiState(
                            comments = currentState().comments,
                            isFavorite = currentState().isFavorite,
                            syncStatus = currentState().syncStatus,
                            errorMessage = error.message,
                        )
                    }
                    .collect { (comments, isFavorite, syncStatus) ->
                        val state = loadedPage.toUiState(
                            comments = comments.map { comment ->
                                comment.toUiModel(resolveUserDisplayName(comment.authorId))
                            },
                            isFavorite = isFavorite,
                            syncStatus = syncStatus,
                        )
                        _uiState.value = state.copy(
                            commentDraft = currentState().commentDraft,
                            isSubmitting = false,
                        )
                    }
            } catch (error: Exception) {
                _uiState.value = PageDetailUiState(
                    errorMessage = error.message ?: "Errore durante il caricamento della pagina.",
                )
            }
        }
    }

    /**
     * Esegue il refresh remoto della parte variabile della pagina.
     *
     * Commenti e preferiti possono cambiare spesso rispetto al contenuto della pagina, quindi
     * vengono aggiornati separatamente senza bloccare la visualizzazione del testo principale.
     *
     * @param pageId pagina per cui aggiornare i commenti
     * @param userId utente per cui aggiornare i preferiti
     * @sideEffects aggiorna flag refresh, cache locale ed eventuale errore UI
     * @threadSafety chiamata da coroutine del ViewModel
     */
    private fun refreshRemoteData(pageId: String, userId: String) {
        viewModelScope.launch {
            isRefreshingRemote.value = true
            runCatching {
                refreshPageComments(pageId)
                refreshFavoritePages(userId)
            }.onFailure { error ->
                _uiState.value = currentState().copy(
                    errorMessage = error.message ?: "Errore durante l'aggiornamento della pagina.",
                )
            }.also {
                isRefreshingRemote.value = false
            }
        }
    }

    /**
     * Converte la pagina di dominio nello stato completo della schermata.
     *
     * La conversione include autore, media, commenti e preferito già risolti, lasciando al
     * Fragment solo il binding delle view.
     *
     * @param comments commenti già pronti per la UI
     * @param isFavorite stato preferito corrente
     * @param syncStatus stato sync da mostrare
     * @param errorMessage errore opzionale da propagare alla schermata
     * @return stato UI della pagina
     * @sideEffects può leggere la cache/profilo autore
     * @threadSafety chiamata da coroutine del ViewModel
     */
    private suspend fun DiaryPage.toUiState(
        comments: List<CommentUiModel>,
        isFavorite: Boolean,
        syncStatus: SyncStatusUiModel = SyncStatusUiModel(),
        errorMessage: String? = null,
    ): PageDetailUiState =
        PageDetailUiState(
            pageId = id,
            dateText = pageDate,
            authorText = resolveUserDisplayName(authorId),
            text = text,
            imageUri = imageUri,
            audioUri = audioUri,
            comments = comments,
            isFavorite = isFavorite,
            syncStatus = syncStatus,
            errorMessage = errorMessage,
        )

    /**
     * Converte un commento di dominio nel modello Compose.
     *
     * @param authorName nome autore già risolto
     * @return modello UI del commento
     * @sideEffects nessuno
     * @threadSafety stateless
     */
    private fun Comment.toUiModel(authorName: String): CommentUiModel =
        CommentUiModel(
            commentId = id,
            authorText = authorName,
            text = text,
            createdAtText = DateUtils.formatTimestampForUi(createdAt),
        )

    /**
     * Risolve e memorizza il nome visualizzato per un utente.
     *
     * La cache evita lookup ripetuti mentre la lista commenti viene riconsegnata dai Flow,
     * riducendo lavoro inutile durante refresh e nuovi commenti.
     *
     * @param userId identificativo dell'autore
     * @return nome da mostrare nella UI
     * @sideEffects può leggere il profilo utente e aggiornare la cache in memoria
     * @threadSafety chiamata da coroutine del ViewModel
     */
    private suspend fun resolveUserDisplayName(userId: String): String {
        if (userId.isBlank()) return userId
        userDisplayNames[userId]?.let { displayName -> return displayName }

        val displayName = getUserProfileById(userId)?.displayName() ?: userId
        userDisplayNames[userId] = displayName
        return displayName
    }

    private fun UserProfile.displayName(): String =
        username.ifBlank { fullName.orEmpty() }.ifBlank { id }

    /**
     * Restituisce lo stato corrente o uno stato vuoto di fallback.
     *
     * Questo evita controlli null ripetuti nelle transizioni di submit/refresh.
     *
     * @return stato UI corrente
     * @sideEffects nessuno
     * @threadSafety leggere dal main thread UI
     */
    private fun currentState(): PageDetailUiState =
        _uiState.value ?: PageDetailUiState()
}
