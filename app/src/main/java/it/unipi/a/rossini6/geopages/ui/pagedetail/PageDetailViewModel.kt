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
import it.unipi.a.rossini6.geopages.domain.usecase.auth.CreateLocalUserUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.GetCurrentUserUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.GetUserProfileByIdUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.comment.AddCommentUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.comment.GetPageCommentsUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.comment.RefreshPageCommentsUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.favorite.GetFavoritePagesUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.favorite.RefreshFavoritePagesUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.favorite.ToggleFavoriteUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.page.GetDiaryPageByIdUseCase
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class PageDetailViewModel(
    private val pageId: String?,
    private val getCurrentUser: GetCurrentUserUseCase,
    private val getUserProfileById: GetUserProfileByIdUseCase,
    private val createLocalUser: CreateLocalUserUseCase,
    private val getDiaryPageById: GetDiaryPageByIdUseCase,
    private val getPageComments: GetPageCommentsUseCase,
    private val refreshPageComments: RefreshPageCommentsUseCase,
    private val addComment: AddCommentUseCase,
    private val getFavoritePages: GetFavoritePagesUseCase,
    private val refreshFavoritePages: RefreshFavoritePagesUseCase,
    private val toggleFavorite: ToggleFavoriteUseCase,
) : ViewModel() {

    private var page: DiaryPage? = null
    private var user: UserProfile? = null
    private val userDisplayNames = mutableMapOf<String, String>()

    private val _uiState = MutableLiveData(PageDetailUiState(isLoading = true))
    val uiState: LiveData<PageDetailUiState> = _uiState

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
                    errorMessage = error.message ?: "Errore durante il salvataggio del commento.",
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
                    errorMessage = error.message ?: "Errore durante l'aggiornamento dei preferiti.",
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

                combine(commentsFlow, favoriteFlow) { comments, isFavorite ->
                    comments to isFavorite
                }
                    .catch { error ->
                        _uiState.value = loadedPage.toUiState(
                            comments = currentState().comments,
                            isFavorite = currentState().isFavorite,
                            errorMessage = error.message,
                        )
                    }
                    .collect { (comments, isFavorite) ->
                        val state = loadedPage.toUiState(
                            comments = comments.map { comment ->
                                comment.toUiModel(resolveUserDisplayName(comment.authorId))
                            },
                            isFavorite = isFavorite,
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
            runCatching {
                refreshPageComments(pageId)
                refreshFavoritePages(userId)
            }.onFailure { error ->
                _uiState.value = currentState().copy(
                    errorMessage = error.message ?: "Errore durante l'aggiornamento della pagina.",
                )
            }
        }
    }

    private suspend fun getOrCreateLocalUser(): UserProfile {
        val existingUser = getCurrentUser()
        if (existingUser != null) return existingUser

        val newUser = UserProfile(
            id = IdGenerator.generateId(),
            username = "Utente locale",
            fullName = null,
            birthDate = null,
            avatarUri = null,
            createdAt = System.currentTimeMillis(),
        )
        createLocalUser(newUser)
        return newUser
    }

    private suspend fun DiaryPage.toUiState(
        comments: List<CommentUiModel>,
        isFavorite: Boolean,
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
