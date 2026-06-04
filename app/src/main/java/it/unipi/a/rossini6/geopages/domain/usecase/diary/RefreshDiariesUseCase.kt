package it.unipi.a.rossini6.geopages.domain.usecase.diary

import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository

class RefreshDiariesUseCase(
    private val diaryRepository: DiaryRepository,
) {
    suspend operator fun invoke() {
        diaryRepository.refreshDiaries()
    }
}
