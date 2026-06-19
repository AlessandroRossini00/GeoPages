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
 * ViewModel che gestisce dettaglio pagina, commenti e preferiti.
 * Prepara UiState/UiEvent e mantiene la logica fuori dal Fragment.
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

    fun onCommentDraftChanged(text: String) {
        _uiState.value = currentState().copy(commentDraft = text, errorMessage = null)
    }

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

    fun refreshRemoteData() {
        val currentPage = page ?: return
        val currentUser = user ?: return

        refreshRemoteData(
            pageId = currentPage.id,
            userId = currentUser.id,
        )
    }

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

    private fun Comment.toUiModel(authorName: String): CommentUiModel =
        CommentUiModel(
            commentId = id,
            authorText = authorName,
            text = text,
            createdAtText = DateUtils.formatTimestampForUi(createdAt),
        )

    private suspend fun resolveUserDisplayName(userId: String): String {
        if (userId.isBlank()) return userId
        userDisplayNames[userId]?.let { displayName -> return displayName }

        val displayName = getUserProfileById(userId)?.displayName() ?: userId
        userDisplayNames[userId] = displayName
        return displayName
    }

    private fun UserProfile.displayName(): String =
        username.ifBlank { fullName.orEmpty() }.ifBlank { id }

    private fun currentState(): PageDetailUiState =
        _uiState.value ?: PageDetailUiState()
}
