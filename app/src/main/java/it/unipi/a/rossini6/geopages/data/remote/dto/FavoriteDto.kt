package it.unipi.a.rossini6.geopages.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
/**
 * DTO Supabase per favorite: resta nel data layer e non arriva alla UI.
 */
data class FavoriteDto(
    val id: String,
    @SerialName("user_id")
    val userId: String,
    @SerialName("page_id")
    val pageId: String,
    @SerialName("created_at")
    val createdAt: Long,
)
