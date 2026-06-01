package it.unipi.a.rossini6.geopages.domain.model

data class UserProfile(
    val id: String,
    val username: String,
    val avatarUri: String?,
    val createdAt: Long,
)
