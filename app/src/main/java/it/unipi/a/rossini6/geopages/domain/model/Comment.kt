package it.unipi.a.rossini6.geopages.domain.model
/**
 * Modello di dominio Comment: rappresenta dati puliti usati da use case e UI.
 */
data class Comment(
    val id: String,
    val pageId: String,
    val authorId: String,
    val text: String,
    val createdAt: Long,
)
