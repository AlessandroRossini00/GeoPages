package it.unipi.a.rossini6.geopages.domain.model
/**
 * Modello di dominio Favorite: rappresenta dati puliti usati da use case e UI.
 */
data class Favorite(
    val id: String,
    val userId: String,
    val pageId: String,
    val createdAt: Long,
)
