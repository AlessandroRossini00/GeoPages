package it.unipi.a.rossini6.geopages.domain.usecase.comment

import it.unipi.a.rossini6.geopages.domain.repository.CommentRepository

import it.unipi.a.rossini6.geopages.domain.model.Comment
import kotlinx.coroutines.flow.Flow

class GetPageCommentsUseCase(
    private val commentRepository: CommentRepository,
) {
    operator fun invoke(pageId: String): Flow<List<Comment>> =
        commentRepository.getPageComments(pageId)
}
