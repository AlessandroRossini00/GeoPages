package it.unipi.a.rossini6.geopages.domain.model

/**
 * Contributo giornaliero scritto dentro un diario.
 *
 * La pagina è separata dal diario perché rappresenta la timeline collaborativa del
 * luogo. Le regole "massimo una pagina al giorno" e "utente vicino al luogo" vivono
 * nei use case, ma il modello conserva i campi necessari per applicarle.
 *
 * @property id identificativo stabile della pagina, generato lato client
 * @property diaryId diario a cui la pagina appartiene
 * @property authorId utente che ha creato il contributo
 * @property pageDate giorno logico della pagina, usato per il vincolo una pagina al giorno
 * @property text contenuto testuale scritto dall'utente
 * @property imageUri immagine opzionale scattata dall'app e associata alla pagina
 * @property audioUri audio opzionale registrato dall'app e associato alla pagina
 * @property createdAt timestamp di creazione usato per ordinamento e sincronizzazione
 * @sideEffects nessuno; modello immutabile
 * @threadSafety sicuro da condividere tra coroutine perché immutabile
 */
data class DiaryPage(
    val id: String,
    val diaryId: String,
    val authorId: String,
    val pageDate: String,
    val text: String,
    val imageUri: String?,
    val audioUri: String?,
    val createdAt: Long,
)
