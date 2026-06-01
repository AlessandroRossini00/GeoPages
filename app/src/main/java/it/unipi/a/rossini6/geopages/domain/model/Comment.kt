package it.unipi.a.rossini6.geopages.domain.model

data class Comment(
    val id: String,
    val pageId: String,
    val authorId: String,
    val text: String,
    val createdAt: Long,
)
