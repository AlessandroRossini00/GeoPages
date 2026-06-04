package it.unipi.a.rossini6.geopages.domain.usecase.page

import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository

class RefreshDiaryPagesUseCase(
    private val diaryRepository: DiaryRepository,
) {
    suspend operator fun invoke(diaryId: String) {
        diaryRepository.refreshDiaryPages(diaryId)
    }
}
