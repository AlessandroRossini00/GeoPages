package it.unipi.a.rossini6.geopages.ui.common

/**
 * Contratto implementato dall'Activity per mostrare un loading globale.
 *
 * I Fragment lo usano quando una transizione o un'operazione asincrona supera i confini
 * della singola schermata, per esempio durante login, navigazione post-auth o refresh
 * che deve coprire tutta la UI. Il chiamante non conosce l'implementazione visuale
 * dell'overlay.
 */
interface GlobalLoadingHost {
    /**
     * Mostra il loading globale con eventuale gestione standard di animazioni/ritardi.
     *
     * @param message messaggio visibile nell'overlay
     * @sideEffects aggiorna lo stato visuale globale dell'Activity
     * @threadSafety chiamare dal main thread Android
     */
    fun showGlobalLoading(message: String)

    /**
     * Mostra subito il loading globale.
     *
     * Usato prima di navigazioni o passaggi delicati dove un ritardo renderebbe visibile
     * uno stato intermedio non utile all'utente.
     *
     * @param message messaggio visibile nell'overlay
     * @sideEffects aggiorna immediatamente lo stato visuale globale dell'Activity
     * @threadSafety chiamare dal main thread Android
     */
    fun showGlobalLoadingImmediately(message: String)

    /**
     * Nasconde il loading globale.
     *
     * @sideEffects aggiorna lo stato visuale globale dell'Activity
     * @threadSafety chiamare dal main thread Android
     */
    fun hideGlobalLoading()

    /**
     * Indica se il loading globale è attualmente visibile.
     *
     * @return `true` se l'overlay globale è mostrato
     * @sideEffects nessuno
     * @threadSafety chiamare dal main thread Android
     */
    fun isGlobalLoadingVisible(): Boolean

    /**
     * Torna indietro mantenendo un feedback di caricamento globale.
     *
     * Serve quando la schermata corrente deve chiudersi mentre l'Activity continua a
     * mostrare un'operazione ancora in corso.
     *
     * @param message messaggio visibile nell'overlay durante la navigazione
     * @sideEffects mostra loading globale e modifica il back stack
     * @threadSafety chiamare dal main thread Android
     */
    fun popBackStackWithGlobalLoading(message: String)
}
