package it.unipi.a.rossini6.geopages.domain.usecase.comment

import it.unipi.a.rossini6.geopages.domain.repository.CommentRepository

import it.unipi.a.rossini6.geopages.domain.model.Comment
/**
 * Use case che racchiude una regola applicativa riusabile dai ViewModel.
 * I ViewModel lo usano per non duplicare regole applicative nella UI.
 */
class AddCommentUseCase(
    private val commentRepository: CommentRepository,
) {
    suspend operator fun invoke(comment: Comment): Boolean {
        if (comment.text.isBlank()) return false

        commentRepository.addComment(comment)
        return true
    }
}
