package it.unipi.a.rossini6.geopages.domain.usecase.favorite

import it.unipi.a.rossini6.geopages.domain.repository.FavoriteRepository

import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
import kotlinx.coroutines.flow.Flow

class GetFavoritePagesUseCase(
    private val favoriteRepository: FavoriteRepository,
) {
    operator fun invoke(userId: String): Flow<List<DiaryPage>> =
        favoriteRepository.getFavoritePages(userId)
}
