package it.unipi.a.rossini6.geopages.domain.usecase.page

import it.unipi.a.rossini6.geopages.domain.repository.DiaryPageRepository

class RefreshDiaryPagesUseCase(
    private val diaryPageRepository: DiaryPageRepository,
) {
    suspend operator fun invoke(diaryId: String) {
        diaryPageRepository.refreshDiaryPages(diaryId)
    }
}
