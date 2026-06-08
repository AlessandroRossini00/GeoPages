package it.unipi.a.rossini6.geopages.domain.usecase.comment

import it.unipi.a.rossini6.geopages.domain.repository.CommentRepository

class RefreshPageCommentsUseCase(
    private val commentRepository: CommentRepository,
) {
    suspend operator fun invoke(pageId: String) {
        commentRepository.refreshPageComments(pageId)
    }
}
