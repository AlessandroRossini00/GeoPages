package it.unipi.a.rossini6.geopages.domain.usecase.page

import it.unipi.a.rossini6.geopages.domain.repository.DiaryPageRepository
/**
 * Use case che racchiude una regola applicativa riusabile dai ViewModel.
 * I ViewModel lo usano per non duplicare regole applicative nella UI.
 */
class RefreshDiaryPagesUseCase(
    private val diaryPageRepository: DiaryPageRepository,
) {
    suspend operator fun invoke(diaryId: String) {
        diaryPageRepository.refreshDiaryPages(diaryId)
    }
}
