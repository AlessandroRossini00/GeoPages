package it.unipi.a.rossini6.geopages.domain.usecase.comment

import it.unipi.a.rossini6.geopages.domain.model.Comment
import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository
import kotlinx.coroutines.flow.Flow

class GetPageCommentsUseCase(
    private val diaryRepository: DiaryRepository,
) {
    operator fun invoke(pageId: String): Flow<List<Comment>> =
        diaryRepository.getPageComments(pageId)
}
