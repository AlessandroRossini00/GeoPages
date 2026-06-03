package it.unipi.a.rossini6.geopages.domain.usecase.page

import it.unipi.a.rossini6.geopages.data.repository.LocalDiaryRepository

import it.unipi.a.rossini6.geopages.core.utils.DateUtils

class HasUserWrittenTodayUseCase(
    private val diaryRepository: LocalDiaryRepository,
) {
    suspend operator fun invoke(diaryId: String, authorId: String): Boolean =
        diaryRepository.hasUserWrittenOnDate(
            diaryId = diaryId,
            authorId = authorId,
            pageDate = DateUtils.todayDateString(),
        )
}
