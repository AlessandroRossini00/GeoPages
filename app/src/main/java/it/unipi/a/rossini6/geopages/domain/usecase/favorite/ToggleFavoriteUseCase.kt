package it.unipi.a.rossini6.geopages.domain.usecase.favorite

import it.unipi.a.rossini6.geopages.data.repository.LocalDiaryRepository


class ToggleFavoriteUseCase(
    private val diaryRepository: LocalDiaryRepository,
) {
    suspend operator fun invoke(userId: String, pageId: String): Boolean =
        diaryRepository.toggleFavorite(userId = userId, pageId = pageId)
}
