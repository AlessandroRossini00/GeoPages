package it.unipi.a.rossini6.geopages.ui.common

/**
 * Eventi one-shot condivisi tra ViewModel e schermate.
 *
 * Gli eventi rappresentano azioni da consumare una sola volta, come mostrare feedback o
 * navigare. Tenerli separati dagli UiState evita che toast, snackbar o navigazioni vengano
 * ripetuti dopo rotazioni o ricreazioni della view.
 */
sealed interface UiEvent {
    /**
     * Richiede la visualizzazione di una snackbar.
     *
     * @property message testo già modellato per supportare stringhe dinamiche o risorse Android
     */
    data class ShowSnackbar(val message: UiText) : UiEvent

    /**
     * Richiede la visualizzazione di un messaggio semplice.
     *
     * Utile per schermate che usano Toast o un feedback locale e non hanno bisogno di
     * risolvere risorse Android nel ViewModel.
     *
     * @property message testo pronto da mostrare all'utente
     */
    data class ShowMessage(val message: String) : UiEvent

    /**
     * Richiede di tornare alla schermata precedente.
     *
     * La navigazione resta un effetto della UI: il ViewModel emette l'intenzione, il
     * Fragment decide come applicarla al `NavController`.
     */
    data object NavigateBack : UiEvent

    /**
     * Segnala che un salvataggio è terminato correttamente.
     *
     * Le schermate possono usarlo per mostrare feedback, chiudersi o aggiornare il back stack.
     */
    data object SaveCompleted : UiEvent
}
