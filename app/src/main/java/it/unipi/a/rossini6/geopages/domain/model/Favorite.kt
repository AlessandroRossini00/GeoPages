package it.unipi.a.rossini6.geopages.domain.model

/**
 * Relazione tra un utente e una pagina salvata tra i preferiti.
 *
 * Il preferito è modellato come entità autonoma, non come flag sulla pagina, perché
 * nel flusso offline-first la relazione deve poter essere creata, rimossa e
 * sincronizzata indipendentemente dal contenuto della pagina.
 *
 * @property id identificativo stabile della relazione preferito
 * @property userId utente che ha salvato la pagina
 * @property pageId pagina salvata tra i preferiti
 * @property createdAt timestamp usato per ordinamento e sincronizzazione
 * @sideEffects nessuno; modello immutabile
 * @threadSafety sicuro da condividere tra coroutine perché immutabile
 */
data class Favorite(
    val id: String,
    val userId: String,
    val pageId: String,
    val createdAt: Long,
)
