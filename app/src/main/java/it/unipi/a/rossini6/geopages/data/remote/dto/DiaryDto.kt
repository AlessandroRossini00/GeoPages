package it.unipi.a.rossini6.geopages.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
/**
 * DTO Supabase per diary: resta nel data layer e non arriva alla UI.
 */
data class DiaryDto(
    val id: String,
    @SerialName("created_by")
    val createdBy: String,
    @SerialName("cover_image_uri")
    val coverImageUri: String,
    val latitude: Double,
    val longitude: Double,
    val address: String? = null,
    @SerialName("created_at")
    val createdAt: Long,
)
