package it.unipi.a.rossini6.geopages.domain.usecase.page

import it.unipi.a.rossini6.geopages.domain.repository.DiaryPageRepository

import it.unipi.a.rossini6.geopages.core.utils.DateUtils
import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
/**
 * Use case che racchiude una regola applicativa riusabile dai ViewModel.
 * I ViewModel lo usano per non duplicare regole applicative nella UI.
 */
class AddDiaryPageUseCase(
    private val diaryPageRepository: DiaryPageRepository,
    private val canWritePageHereUseCase: CanWritePageHereUseCase,
    private val hasUserWrittenTodayUseCase: HasUserWrittenTodayUseCase,
) {
    suspend operator fun invoke(
        page: DiaryPage,
        userLatitude: Double,
        userLongitude: Double,
    ): Boolean {
        if (page.text.isBlank()) return false
        if (page.pageDate != DateUtils.todayDateString()) return false
        if (!canWritePageHereUseCase(page.diaryId, userLatitude, userLongitude)) return false
        if (hasUserWrittenTodayUseCase(page.diaryId, page.authorId)) return false

        diaryPageRepository.addPage(page)
        return true
    }
}
