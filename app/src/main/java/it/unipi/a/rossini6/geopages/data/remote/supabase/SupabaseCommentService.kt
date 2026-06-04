package it.unipi.a.rossini6.geopages.data.remote.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import it.unipi.a.rossini6.geopages.data.remote.dto.CommentDto

class SupabaseCommentService(
    private val client: SupabaseClient,
) {
    suspend fun getComments(): List<CommentDto> =
        client.from(TABLE_COMMENTS)
            .select()
            .decodeList<CommentDto>()

    suspend fun getCommentsByPageId(pageId: String): List<CommentDto> =
        getComments().filter { comment -> comment.pageId == pageId }

    suspend fun upsertComment(comment: CommentDto) {
        client.from(TABLE_COMMENTS).upsert(comment)
    }

    private companion object {
        const val TABLE_COMMENTS = "comments"
    }
}
