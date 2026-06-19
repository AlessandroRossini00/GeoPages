package it.unipi.a.rossini6.geopages.domain.usecase.page

import it.unipi.a.rossini6.geopages.domain.repository.DiaryPageRepository

import it.unipi.a.rossini6.geopages.core.utils.DateUtils
/**
 * Use case che racchiude una regola applicativa riusabile dai ViewModel.
 * I ViewModel lo usano per non duplicare regole applicative nella UI.
 */
class HasUserWrittenTodayUseCase(
    private val diaryPageRepository: DiaryPageRepository,
) {
    suspend operator fun invoke(diaryId: String, authorId: String): Boolean =
        diaryPageRepository.hasUserWrittenOnDate(
            diaryId = diaryId,
            authorId = authorId,
            pageDate = DateUtils.todayDateString(),
        )
}
