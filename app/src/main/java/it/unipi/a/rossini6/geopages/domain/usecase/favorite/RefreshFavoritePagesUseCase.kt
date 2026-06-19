package it.unipi.a.rossini6.geopages.domain.usecase.favorite

import it.unipi.a.rossini6.geopages.domain.repository.FavoriteRepository
/**
 * Use case che racchiude una regola applicativa riusabile dai ViewModel.
 * I ViewModel lo usano per non duplicare regole applicative nella UI.
 */
class RefreshFavoritePagesUseCase(
    private val favoriteRepository: FavoriteRepository,
) {
    suspend operator fun invoke(userId: String) {
        favoriteRepository.refreshFavoritePages(userId)
    }
}
