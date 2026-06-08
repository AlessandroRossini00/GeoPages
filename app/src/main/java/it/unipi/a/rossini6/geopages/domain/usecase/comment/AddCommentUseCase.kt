package it.unipi.a.rossini6.geopages.domain.usecase.comment

import it.unipi.a.rossini6.geopages.domain.repository.CommentRepository

import it.unipi.a.rossini6.geopages.domain.model.Comment

class AddCommentUseCase(
    private val commentRepository: CommentRepository,
) {
    suspend operator fun invoke(comment: Comment): Boolean {
        if (comment.text.isBlank()) return false

        commentRepository.addComment(comment)
        return true
    }
}
