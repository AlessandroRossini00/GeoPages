package it.unipi.a.rossini6.geopages.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Contratto di serializzazione del commento nella tabella remota `comments`.
 *
 * Il DTO descrive solo lo stato remoto confermato. Stati operativi come upload pendente o
 * cancellazioni locali restano nella cache Room e non fanno parte del payload Supabase. I
 * campi annotati con `@SerialName` rendono esplicito il mapping verso le colonne snake_case
 * senza contaminare i nomi del codice Kotlin.
 *
 * @property id identificativo stabile creato dall'app prima della sincronizzazione, così i
 * retry dell'upsert aggiornano lo stesso commento remoto
 * @property pageId pagina a cui appartiene il commento
 * @property authorId utente autore del commento
 * @property text contenuto testuale pubblicato dall'utente
 * @property createdAt timestamp di creazione usato per ordinamenti e riconciliazione offline-first
 * @sideEffects nessuno
 * @threadSafety immutabile; sicuro da condividere tra coroutine dopo la creazione
 */
@Serializable
data class CommentDto(
    val id: String,
    @SerialName("page_id")
    val pageId: String,
    @SerialName("author_id")
    val authorId: String,
    val text: String,
    @SerialName("created_at")
    val createdAt: Long,
)
