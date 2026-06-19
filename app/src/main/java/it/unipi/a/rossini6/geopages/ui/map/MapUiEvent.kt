package it.unipi.a.rossini6.geopages.ui.map
/**
 * Map UI Event gestisce mappa, marker e creazione diario dalla posizione corrente.
 */
sealed interface MapUiEvent {
    data object OpenDiaryCoverCamera : MapUiEvent
    data class ShowDiaryTooCloseDialog(val message: String) : MapUiEvent
    data class ShowMessage(val message: String) : MapUiEvent
}
