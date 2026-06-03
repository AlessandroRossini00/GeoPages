package it.unipi.a.rossini6.geopages.domain.usecase.diary

import it.unipi.a.rossini6.geopages.data.repository.LocalDiaryRepository

import it.unipi.a.rossini6.geopages.domain.model.Diary

class GetDiaryByIdUseCase(
    private val diaryRepository: LocalDiaryRepository,
) {
    suspend operator fun invoke(diaryId: String): Diary? =
        diaryRepository.getDiaryById(diaryId)
}
