package it.unipi.a.rossini6.geopages.domain.usecase.page

import it.unipi.a.rossini6.geopages.data.repository.LocalDiaryRepository

import it.unipi.a.rossini6.geopages.domain.model.DiaryPage

class GetDiaryPageByIdUseCase(
    private val diaryRepository: LocalDiaryRepository,
) {
    suspend operator fun invoke(pageId: String): DiaryPage? =
        diaryRepository.getPageById(pageId)
}
