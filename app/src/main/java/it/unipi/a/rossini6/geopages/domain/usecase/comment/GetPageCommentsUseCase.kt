package it.unipi.a.rossini6.geopages.domain.usecase.comment

import it.unipi.a.rossini6.geopages.data.repository.LocalDiaryRepository

import it.unipi.a.rossini6.geopages.domain.model.Comment
import kotlinx.coroutines.flow.Flow

class GetPageCommentsUseCase(
    private val diaryRepository: LocalDiaryRepository,
) {
    operator fun invoke(pageId: String): Flow<List<Comment>> =
        diaryRepository.getPageComments(pageId)
}
