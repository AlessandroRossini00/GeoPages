package it.unipi.a.rossini6.geopages.domain.repository

import it.unipi.a.rossini6.geopages.domain.model.Comment
import kotlinx.coroutines.flow.Flow
/**
 * Repository che definisce il contratto che il dominio usa senza conoscere l implementazione concreta.
 * Tiene il resto dell app separato dai dettagli di persistenza e rete.
 */
interface CommentRepository {
    fun getPageComments(pageId: String): Flow<List<Comment>>

    suspend fun refreshPageComments(pageId: String)

    suspend fun addComment(comment: Comment)
}
