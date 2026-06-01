package it.unipi.a.rossini6.geopages.domain.usecase.diary

import it.unipi.a.rossini6.geopages.domain.model.Diary
import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository

class GetDiaryByIdUseCase(
    private val diaryRepository: DiaryRepository,
) {
    suspend operator fun invoke(diaryId: String): Diary? =
        diaryRepository.getDiaryById(diaryId)
}
