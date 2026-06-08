package it.unipi.a.rossini6.geopages.domain.usecase.favorite

import it.unipi.a.rossini6.geopages.domain.repository.FavoriteRepository


class ToggleFavoriteUseCase(
    private val favoriteRepository: FavoriteRepository,
) {
    suspend operator fun invoke(userId: String, pageId: String): Boolean =
        favoriteRepository.toggleFavorite(userId = userId, pageId = pageId)
}
