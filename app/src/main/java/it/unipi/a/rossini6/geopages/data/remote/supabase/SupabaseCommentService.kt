package it.unipi.a.rossini6.geopages.data.remote.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import it.unipi.a.rossini6.geopages.data.remote.dto.CommentDto
/**
 * Supabase Comment Service isola le chiamate Supabase dietro un servizio dedicato.
 */
class SupabaseCommentService(
    private val client: SupabaseClient,
) {
    suspend fun getComments(): List<CommentDto> =
        client.from(TABLE_COMMENTS)
            .select()
            .decodeList<CommentDto>()

    suspend fun getCommentsByPageId(pageId: String): List<CommentDto> =
        client.from(TABLE_COMMENTS)
            .select {
                filter {
                    eq("page_id", pageId)
                }
            }
            .decodeList<CommentDto>()

    suspend fun upsertComment(comment: CommentDto) {
        client.from(TABLE_COMMENTS).upsert(comment)
    }

    private companion object {
        const val TABLE_COMMENTS = "comments"
    }
}
