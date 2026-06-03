package it.unipi.a.rossini6.geopages.domain.usecase.page

import it.unipi.a.rossini6.geopages.data.repository.LocalDiaryRepository

import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
import kotlinx.coroutines.flow.Flow

class GetDiaryPagesUseCase(
    private val diaryRepository: LocalDiaryRepository,
) {
    operator fun invoke(diaryId: String): Flow<List<DiaryPage>> =
        diaryRepository.getDiaryPages(diaryId)
}
