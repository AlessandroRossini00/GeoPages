package it.unipi.a.rossini6.geopages.domain.usecase.page

import it.unipi.a.rossini6.geopages.domain.repository.DiaryPageRepository

import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
/**
 * Use case che racchiude una regola applicativa riusabile dai ViewModel.
 * I ViewModel lo usano per non duplicare regole applicative nella UI.
 */
class GetDiaryPageByIdUseCase(
    private val diaryPageRepository: DiaryPageRepository,
) {
    suspend operator fun invoke(pageId: String): DiaryPage? =
        diaryPageRepository.getPageById(pageId)
}
