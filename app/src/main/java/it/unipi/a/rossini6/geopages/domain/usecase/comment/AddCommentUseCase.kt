package it.unipi.a.rossini6.geopages.domain.usecase.comment

import it.unipi.a.rossini6.geopages.data.repository.LocalDiaryRepository

import it.unipi.a.rossini6.geopages.domain.model.Comment

class AddCommentUseCase(
    private val diaryRepository: LocalDiaryRepository,
) {
    suspend operator fun invoke(comment: Comment): Boolean {
        if (comment.text.isBlank()) return false

        diaryRepository.addComment(comment)
        return true
    }
}
