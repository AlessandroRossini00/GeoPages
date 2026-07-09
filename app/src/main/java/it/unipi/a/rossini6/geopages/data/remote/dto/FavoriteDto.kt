package it.unipi.a.rossini6.geopages.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Contratto di serializzazione del preferito nella tabella remota `favorites`.
 *
 * Il remoto rappresenta i preferiti attivi confermati. Soft delete e stati pendenti sono
 * dettagli della cache locale usati per sincronizzare azioni eseguite offline. I campi
 * annotati con `@SerialName` mantengono esplicito il mapping tra nomi Kotlin e colonne
 * snake_case dello schema Supabase.
 *
 * @property id identificativo stabile creato dall'app prima della sincronizzazione, così i
 * retry dell'upsert aggiornano la stessa relazione remota
 * @property userId utente proprietario del preferito
 * @property pageId pagina salvata tra i preferiti
 * @property createdAt timestamp di creazione usato per ordinamenti e riconciliazione offline-first
 * @sideEffects nessuno
 * @threadSafety immutabile; sicuro da condividere tra coroutine dopo la creazione
 */
@Serializable
data class FavoriteDto(
    val id: String,
    @SerialName("user_id")
    val userId: String,
    @SerialName("page_id")
    val pageId: String,
    @SerialName("created_at")
    val createdAt: Long,
)
