package it.unipi.a.rossini6.geopages.domain.model

/**
 * Commento associato a una pagina di diario.
 *
 * Il commento resta un modello minimale perché non contiene logica di permesso o
 * informazioni UI dell'autore. Quelle informazioni vengono risolte dai repository o
 * dai ViewModel quando servono alla schermata.
 *
 * @property id identificativo stabile del commento, generato lato client
 * @property pageId pagina a cui il commento appartiene
 * @property authorId utente che ha scritto il commento
 * @property text contenuto testuale del commento
 * @property createdAt timestamp di creazione usato per ordinamento e sincronizzazione
 * @sideEffects nessuno; modello immutabile
 * @threadSafety sicuro da condividere tra coroutine perché immutabile
 */
data class Comment(
    val id: String,
    val pageId: String,
    val authorId: String,
    val text: String,
    val createdAt: Long,
)
