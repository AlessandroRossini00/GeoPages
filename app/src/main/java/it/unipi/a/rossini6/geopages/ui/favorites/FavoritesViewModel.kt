package it.unipi.a.rossini6.geopages.ui.favorites

import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import it.unipi.a.rossini6.geopages.core.utils.DateUtils
import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
import it.unipi.a.rossini6.geopages.domain.usecase.auth.GetCurrentUserUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.GetUserProfileByIdUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.favorite.GetFavoritePagesUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.favorite.RefreshFavoritePagesUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.sync.ObserveSyncStatusUseCase
import it.unipi.a.rossini6.geopages.ui.common.toUiModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
/**
 * ViewModel che gestisce la lista delle pagine preferite.
 * Prepara UiState/UiEvent e mantiene la logica fuori dal Fragment.
 */
class FavoritesViewModel(
    private val getCurrentUser: GetCurrentUserUseCase,
    private val getUserProfileById: GetUserProfileByIdUseCase,
    private val getFavoritePages: GetFavoritePagesUseCase,
    private val refreshFavoritePages: RefreshFavoritePagesUseCase,
    private val observeSyncStatus: ObserveSyncStatusUseCase,
) : ViewModel() {
    private val isRefreshing = MutableStateFlow(false)

    val uiState: LiveData<FavoritesUiState> = observeFavoritePages().asLiveData()

    init {
        refreshFavorites()
    }

    fun refreshFavorites() {
        if (isRefreshing.value) return
        viewModelScope.launch {
            val user = getCurrentUser() ?: return@launch
            isRefreshing.value = true
            runCatching {
                refreshFavoritePages(user.id)
            }.also {
                isRefreshing.value = false
            }
        }
    }

    private fun observeFavoritePages(): Flow<FavoritesUiState> = flow {
        emit(FavoritesUiState(isLoading = true))
        val user = getCurrentUser()
        if (user == null) {
            emit(FavoritesUiState())
            return@flow
        }

        combine(
            getFavoritePages(user.id),
            observeSyncStatus(isRefreshing),
        ) { pages, syncStatus ->
            pages to syncStatus.toUiModel()
        }
            .catch { error ->
                emit(FavoritesUiState(errorMessage = error.message))
            }
            .collect { (pages, syncStatus) ->
                emit(
                    FavoritesUiState(
                        isLoading = false,
                        pages = pages.toUiModels(),
                        syncStatus = syncStatus,
                    ),
                )
            }
    }

    private suspend fun List<DiaryPage>.toUiModels(): List<FavoritePageUiModel> {
        val authorNames = map { page -> page.authorId }
            .distinct()
            .associateWith { authorId ->
                getUserProfileById(authorId)?.username ?: authorId
            }

        return map { page ->
            FavoritePageUiModel(
                pageId = page.id,
                diaryId = page.diaryId,
                dateText = DateUtils.formatTimestampForUi(page.createdAt),
                previewText = page.text,
                authorText = authorNames[page.authorId] ?: page.authorId,
                hasImage = !page.imageUri.isNullOrBlank(),
                hasAudio = !page.audioUri.isNullOrBlank(),
            )
        }
    }
}
