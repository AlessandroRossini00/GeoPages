package it.unipi.a.rossini6.geopages.domain.usecase.page

import it.unipi.a.rossini6.geopages.domain.repository.DiaryPageRepository

import it.unipi.a.rossini6.geopages.domain.model.DiaryPage

class GetDiaryPageByIdUseCase(
    private val diaryPageRepository: DiaryPageRepository,
) {
    suspend operator fun invoke(pageId: String): DiaryPage? =
        diaryPageRepository.getPageById(pageId)
}
