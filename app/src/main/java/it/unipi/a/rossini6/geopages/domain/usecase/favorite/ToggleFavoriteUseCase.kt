package it.unipi.a.rossini6.geopages.domain.usecase.favorite

import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository


class ToggleFavoriteUseCase(
    private val diaryRepository: DiaryRepository,
) {
    suspend operator fun invoke(userId: String, pageId: String): Boolean =
        diaryRepository.toggleFavorite(userId = userId, pageId = pageId)
}
