package it.unipi.a.rossini6.geopages.ui.favorites

import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.liveData
import it.unipi.a.rossini6.geopages.domain.usecase.auth.GetCurrentUserUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.favorite.GetFavoritePagesUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.favorite.RefreshFavoritePagesUseCase
import kotlinx.coroutines.flow.catch

class FavoritesViewModel(
    private val getCurrentUser: GetCurrentUserUseCase,
    private val getFavoritePages: GetFavoritePagesUseCase,
    private val refreshFavoritePages: RefreshFavoritePagesUseCase,
) : ViewModel() {
    val uiState: LiveData<FavoritesUiState> = liveData {
        emit(FavoritesUiState(isLoading = true))

        val user = getCurrentUser()
        if (user == null) {
            emit(FavoritesUiState())
            return@liveData
        }

        refreshFavoritePages(user.id)

        getFavoritePages(user.id)
            .catch { error ->
                emit(FavoritesUiState(errorMessage = error.message))
            }
            .collect { pages ->
                emit(
                    FavoritesUiState(
                        pages = pages.map { page ->
                            FavoritePageUiModel(
                                pageId = page.id,
                                diaryId = page.diaryId,
                                dateText = page.pageDate,
                                previewText = page.text,
                                authorText = "Autore: ${page.authorId}",
                            )
                        },
                    ),
                )
            }
    }
}
