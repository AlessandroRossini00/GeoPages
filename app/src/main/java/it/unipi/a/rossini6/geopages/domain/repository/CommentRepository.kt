package it.unipi.a.rossini6.geopages.domain.repository

import it.unipi.a.rossini6.geopages.domain.model.Comment
import kotlinx.coroutines.flow.Flow

interface CommentRepository {
    fun getPageComments(pageId: String): Flow<List<Comment>>

    suspend fun refreshPageComments(pageId: String)

    suspend fun addComment(comment: Comment)
}
