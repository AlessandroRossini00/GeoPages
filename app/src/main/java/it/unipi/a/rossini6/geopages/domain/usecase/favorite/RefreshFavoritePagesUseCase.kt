package it.unipi.a.rossini6.geopages.domain.usecase.favorite

import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository

class RefreshFavoritePagesUseCase(
    private val diaryRepository: DiaryRepository,
) {
    suspend operator fun invoke(userId: String) {
        diaryRepository.refreshFavoritePages(userId)
    }
}
