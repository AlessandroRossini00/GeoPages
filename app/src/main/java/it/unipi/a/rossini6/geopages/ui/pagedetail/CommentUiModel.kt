package it.unipi.a.rossini6.geopages.ui.pagedetail

/**
 * Modello UI di un commento mostrato nel dettaglio pagina.
 *
 * Il ViewModel risolve autore e data prima del rendering, così la sezione Compose dei
 * commenti resta indipendente da domain model, repository e formattazione.
 *
 * @property commentId identificativo stabile del commento
 * @property authorText nome autore già risolto dal profilo quando disponibile
 * @property text contenuto del commento
 * @property createdAtText data già formattata per la UI
 * @sideEffects nessuno; modello immutabile
 * @threadSafety sicuro da condividere perché immutabile
 */
data class CommentUiModel(
    val commentId: String,
    val authorText: String,
    val text: String,
    val createdAtText: String,
)
