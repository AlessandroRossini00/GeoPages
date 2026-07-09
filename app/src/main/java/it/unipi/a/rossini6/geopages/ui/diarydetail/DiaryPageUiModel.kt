package it.unipi.a.rossini6.geopages.ui.diarydetail

/**
 * Modello di riga per la timeline del diario.
 *
 * L'adapter riceve solo valori già pronti per il rendering: date, autore, conteggio
 * commenti e flag media/preferito sono risolti dal ViewModel per lasciare il RecyclerView
 * privo di logica applicativa.
 *
 * @property pageId identificativo della pagina usato per navigare al dettaglio
 * @property dateText data già formattata per la UI
 * @property authorName nome autore risolto dal profilo quando disponibile
 * @property text contenuto testuale della pagina
 * @property hasImage indica se mostrare l'indicatore immagine
 * @property hasAudio indica se mostrare l'indicatore audio
 * @property commentCountText conteggio commenti già formattato
 * @property isFavorite stato preferito della pagina per l'utente corrente
 * @sideEffects nessuno; modello immutabile
 * @threadSafety sicuro da condividere perché immutabile
 */
data class DiaryPageUiModel(
    val pageId: String,
    val dateText: String,
    val authorName: String,
    val text: String,
    val hasImage: Boolean,
    val hasAudio: Boolean,
    val commentCountText: String,
    val isFavorite: Boolean,
)
