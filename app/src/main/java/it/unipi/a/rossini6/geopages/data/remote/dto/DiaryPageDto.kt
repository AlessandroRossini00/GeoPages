package it.unipi.a.rossini6.geopages.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Contratto di serializzazione della pagina nella tabella remota `diary_pages`.
 *
 * I riferimenti media sono trattati come valori opachi: upload, download e conversione tra
 * URI locali e remoti restano responsabilità dei repository e dei servizi storage. I campi
 * annotati con `@SerialName` rendono esplicito il mapping verso lo schema remoto snake_case
 * e tengono il modello Kotlin indipendente dai nomi delle colonne.
 *
 * @property id identificativo stabile creato dall'app prima della sincronizzazione, così i
 * retry dell'upsert aggiornano la stessa pagina remota
 * @property diaryId diario a cui appartiene la pagina
 * @property authorId utente autore del contributo
 * @property pageDate data normalizzata usata dalla regola "una pagina al giorno"
 * @property text contenuto testuale della pagina
 * @property imageUri riferimento opzionale all'immagine, già normalizzato dal layer media/storage
 * @property audioUri riferimento opzionale all'audio, già normalizzato dal layer media/storage
 * @property createdAt timestamp di creazione usato per ordinamenti e riconciliazione offline-first
 * @sideEffects nessuno
 * @threadSafety immutabile; sicuro da condividere tra coroutine dopo la creazione
 */
@Serializable
data class DiaryPageDto(
    val id: String,
    @SerialName("diary_id")
    val diaryId: String,
    @SerialName("author_id")
    val authorId: String,
    @SerialName("page_date")
    val pageDate: String,
    val text: String,
    @SerialName("image_uri")
    val imageUri: String? = null,
    @SerialName("audio_uri")
    val audioUri: String? = null,
    @SerialName("created_at")
    val createdAt: Long,
)
