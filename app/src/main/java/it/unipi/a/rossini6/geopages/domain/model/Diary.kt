package it.unipi.a.rossini6.geopages.domain.model
/**
 * Modello di dominio Diary: rappresenta dati puliti usati da use case e UI.
 */
data class Diary(
    val id: String,
    val createdBy: String,
    val coverImageUri: String,
    val latitude: Double,
    val longitude: Double,
    val address: String?,
    val createdAt: Long,
)
