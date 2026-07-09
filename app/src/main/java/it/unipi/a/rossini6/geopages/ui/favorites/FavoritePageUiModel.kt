package it.unipi.a.rossini6.geopages.ui.favorites

/**
 * Modello di riga per una pagina salvata tra i preferiti.
 *
 * Il ViewModel prepara testi e flag media in anticipo, così la schermata Compose resta un
 * layer di rendering e non contiene regole su autori, date o contenuti della pagina.
 *
 * @property pageId identificativo della pagina usato per aprire il dettaglio
 * @property diaryId identificativo del diario proprietario, utile per flussi che richiedono contesto
 * @property dateText data già formattata per la UI
 * @property previewText anteprima del testo della pagina
 * @property authorText nome autore già risolto dal profilo quando disponibile
 * @property hasImage indica se mostrare il badge immagine
 * @property hasAudio indica se mostrare il badge audio
 * @sideEffects nessuno; modello immutabile
 * @threadSafety sicuro da condividere perché immutabile
 */
data class FavoritePageUiModel(
    val pageId: String,
    val diaryId: String,
    val dateText: String,
    val previewText: String,
    val authorText: String,
    val hasImage: Boolean,
    val hasAudio: Boolean,
)
