package it.unipi.a.rossini6.geopages.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
/**
 * DTO Supabase per comment: resta nel data layer e non arriva alla UI.
 */
data class CommentDto(
    val id: String,
    @SerialName("page_id")
    val pageId: String,
    @SerialName("author_id")
    val authorId: String,
    val text: String,
    @SerialName("created_at")
    val createdAt: Long,
)
