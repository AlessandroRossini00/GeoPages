package it.unipi.a.rossini6.geopages.domain.usecase.page

import it.unipi.a.rossini6.geopages.domain.repository.DiaryPageRepository

import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
import kotlinx.coroutines.flow.Flow
/**
 * Use case che racchiude una regola applicativa riusabile dai ViewModel.
 * I ViewModel lo usano per non duplicare regole applicative nella UI.
 */
class GetDiaryPagesUseCase(
    private val diaryPageRepository: DiaryPageRepository,
) {
    operator fun invoke(diaryId: String): Flow<List<DiaryPage>> =
        diaryPageRepository.getDiaryPages(diaryId)
}
