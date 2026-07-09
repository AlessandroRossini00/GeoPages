package it.unipi.a.rossini6.geopages.ui.createpage

/**
 * Stato della schermata di creazione pagina.
 *
 * Lo stato combina dati del diario, contenuto inserito dall'utente, media opzionali e
 * risultati delle regole applicative. Il Fragment lo usa solo per renderizzare la UI,
 * mentre il ViewModel coordina caricamento, posizione e salvataggio.
 *
 * @property diaryId identificativo del diario su cui si sta scrivendo
 * @property diaryTitle titolo/indirizzo mostrato nella schermata
 * @property positionText coordinate del diario formattate per la UI
 * @property distanceText distanza dell'utente dal diario formattata per la UI
 * @property text testo della pagina inserito dall'utente
 * @property imageUri URI dell'immagine opzionale scattata con la fotocamera interna
 * @property audioUri URI dell'audio opzionale registrato dalla schermata
 * @property isLoading indica caricamento del diario o rilevamento delle regole iniziali
 * @property isSaving indica salvataggio pagina in corso
 * @property canWritePageHere esito della regola di vicinanza al diario, `null` se non ancora calcolato
 * @property hasUserWrittenToday esito della regola una pagina al giorno, `null` se non ancora calcolato
 * @property errorMessage messaggio transitorio da mostrare all'utente
 * @sideEffects nessuno; stato immutabile
 * @threadSafety sicuro da condividere perché immutabile
 */
data class CreatePageUiState(
    val diaryId: String? = null,
    val diaryTitle: String = "",
    val positionText: String = "",
    val distanceText: String = "",
    val text: String = "",
    val imageUri: String? = null,
    val audioUri: String? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val canWritePageHere: Boolean? = null,
    val hasUserWrittenToday: Boolean? = null,
    val errorMessage: String? = null,
)
