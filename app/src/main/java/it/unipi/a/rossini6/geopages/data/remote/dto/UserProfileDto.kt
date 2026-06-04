package it.unipi.a.rossini6.geopages.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class UserProfileDto(
    val id: String,
    val username: String,
    @SerialName("avatar_uri")
    val avatarUri: String? = null,
    @SerialName("created_at")
    val createdAt: Long,
)
