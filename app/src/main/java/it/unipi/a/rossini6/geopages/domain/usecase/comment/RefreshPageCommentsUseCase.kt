package it.unipi.a.rossini6.geopages.domain.usecase.comment

import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository

class RefreshPageCommentsUseCase(
    private val diaryRepository: DiaryRepository,
) {
    suspend operator fun invoke(pageId: String) {
        diaryRepository.refreshPageComments(pageId)
    }
}
