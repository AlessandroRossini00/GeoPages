package it.unipi.a.rossini6.geopages.ui.map

/**
 * Eventi one-shot emessi dal ViewModel verso la schermata mappa.
 *
 * Separiamo questi eventi dallo stato perché camera, dialog e toast devono essere consumati
 * una sola volta e non ripetuti dopo rotazioni o nuove osservazioni dello stato.
 *
 * @sideEffects nessuno; descrive azioni che il Fragment eseguirà
 * @threadSafety sicuro da condividere perché immutabile
 */
sealed interface MapUiEvent {
    /**
     * Richiede l'apertura della camera per scattare la cover obbligatoria del diario.
     */
    data object OpenDiaryCoverCamera : MapUiEvent

    /**
     * Segnala che la regola di distanza minima tra diari impedisce la creazione.
     *
     * @property message testo da mostrare nel dialog
     */
    data class ShowDiaryTooCloseDialog(val message: String) : MapUiEvent

    /**
     * Messaggio breve da mostrare come feedback operativo.
     *
     * @property message testo già pronto per l'utente
     */
    data class ShowMessage(val message: String) : MapUiEvent
}
