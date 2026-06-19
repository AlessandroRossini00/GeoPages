package it.unipi.a.rossini6.geopages.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
/**
 * DTO Supabase per diary page: resta nel data layer e non arriva alla UI.
 */
data class DiaryPageDto(
    val id: String,
    @SerialName("diary_id")
    val diaryId: String,
    @SerialName("author_id")
    val authorId: String,
    @SerialName("page_date")
    val pageDate: String,
    val text: String,
    @SerialName("image_uri")
    val imageUri: String? = null,
    @SerialName("audio_uri")
    val audioUri: String? = null,
    @SerialName("created_at")
    val createdAt: Long,
)
