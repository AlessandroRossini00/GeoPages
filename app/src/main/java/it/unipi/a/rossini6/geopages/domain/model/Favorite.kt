package it.unipi.a.rossini6.geopages.domain.model

data class Favorite(
    val id: String,
    val userId: String,
    val pageId: String,
    val createdAt: Long,
)
