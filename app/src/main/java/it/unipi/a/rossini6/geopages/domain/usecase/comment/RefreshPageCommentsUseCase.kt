package it.unipi.a.rossini6.geopages.domain.usecase.comment

import it.unipi.a.rossini6.geopages.domain.repository.CommentRepository
/**
 * Use case che racchiude una regola applicativa riusabile dai ViewModel.
 * I ViewModel lo usano per non duplicare regole applicative nella UI.
 */
class RefreshPageCommentsUseCase(
    private val commentRepository: CommentRepository,
) {
    suspend operator fun invoke(pageId: String) {
        commentRepository.refreshPageComments(pageId)
    }
}
