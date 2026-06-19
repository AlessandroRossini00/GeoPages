package it.unipi.a.rossini6.geopages.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
/**
 * DTO Supabase per user profile: resta nel data layer e non arriva alla UI.
 */
data class UserProfileDto(
    val id: String,
    val username: String,
    @SerialName("full_name")
    val fullName: String? = null,
    @SerialName("birth_date")
    val birthDate: String? = null,
    @SerialName("avatar_uri")
    val avatarUri: String? = null,
    @SerialName("created_at")
    val createdAt: Long,
)
