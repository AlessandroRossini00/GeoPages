package it.unipi.a.rossini6.geopages.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Contratto di serializzazione del diario nella tabella remota `diaries`.
 *
 * Il DTO riflette lo schema remoto e non deve arrivare alla UI: eventuali cambiamenti di
 * Supabase vengono assorbiti dai mapper senza propagarsi al dominio. I campi annotati con
 * `@SerialName` documentano il mapping verso colonne snake_case e impediscono che lo schema
 * remoto condizioni i nomi usati nel codice Kotlin.
 *
 * @property id identificativo stabile creato dall'app prima della sincronizzazione, così
 * retry e upsert lavorano sempre sullo stesso record remoto
 * @property createdBy identificativo dell'utente autore e proprietario iniziale del diario
 * @property coverImageUri URL remoto della copertina già caricato su Supabase Storage
 * @property latitude latitudine del luogo associato al diario
 * @property longitude longitudine del luogo associato al diario
 * @property address indirizzo opzionale usato come descrizione, non come fonte delle regole geografiche
 * @property createdAt timestamp di creazione usato per ordinamenti e riconciliazione offline-first
 * @sideEffects nessuno
 * @threadSafety immutabile; sicuro da condividere tra coroutine dopo la creazione
 */
@Serializable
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
