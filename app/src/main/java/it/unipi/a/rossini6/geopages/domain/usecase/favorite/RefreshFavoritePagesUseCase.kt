package it.unipi.a.rossini6.geopages.domain.usecase.favorite

import it.unipi.a.rossini6.geopages.domain.repository.FavoriteRepository

class RefreshFavoritePagesUseCase(
    private val favoriteRepository: FavoriteRepository,
) {
    suspend operator fun invoke(userId: String) {
        favoriteRepository.refreshFavoritePages(userId)
    }
}
