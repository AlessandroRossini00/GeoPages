package it.unipi.a.rossini6.geopages.ui.pagedetail

import it.unipi.a.rossini6.geopages.ui.common.SyncStatusUiModel

/**
 * Stato renderizzato dalla schermata dettaglio pagina.
 *
 * Contiene sia il contenuto della pagina sia lo stato operativo di commenti, preferiti e
 * sync. Il Fragment può quindi aggiornare XML e Compose leggendo un'unica sorgente di verità.
 *
 * @property isLoading indica il caricamento iniziale della pagina
 * @property isSubmitting indica un'operazione utente in corso, come commento o preferito
 * @property pageId identificativo della pagina, `null` quando il contenuto non è disponibile
 * @property dateText data della pagina già pronta per la UI
 * @property authorText autore della pagina già risolto
 * @property text contenuto testuale della pagina
 * @property imageUri URI opzionale dell'immagine allegata
 * @property audioUri URI opzionale dell'audio allegato
 * @property comments commenti già convertiti per la sezione Compose
 * @property commentDraft testo corrente dell'input commento
 * @property isFavorite stato preferito della pagina per l'utente corrente
 * @property syncStatus stato UI della sincronizzazione offline-first
 * @property errorMessage errore bloccante o feedback non bloccante da mostrare
 * @sideEffects nessuno; stato immutabile
 * @threadSafety sicuro da condividere perché immutabile
 */
data class PageDetailUiState(
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val pageId: String? = null,
    val dateText: String = "",
    val authorText: String = "",
    val text: String = "",
    val imageUri: String? = null,
    val audioUri: String? = null,
    val comments: List<CommentUiModel> = emptyList(),
    val commentDraft: String = "",
    val isFavorite: Boolean = false,
    val syncStatus: SyncStatusUiModel = SyncStatusUiModel(),
    val errorMessage: String? = null,
)
