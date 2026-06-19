package it.unipi.a.rossini6.geopages.domain.usecase.diary

import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository

import it.unipi.a.rossini6.geopages.domain.model.Diary
/**
 * Use case che racchiude una regola applicativa riusabile dai ViewModel.
 * I ViewModel lo usano per non duplicare regole applicative nella UI.
 */
class GetDiaryByIdUseCase(
    private val diaryRepository: DiaryRepository,
) {
    suspend operator fun invoke(diaryId: String): Diary? =
        diaryRepository.getDiaryById(diaryId)
}
