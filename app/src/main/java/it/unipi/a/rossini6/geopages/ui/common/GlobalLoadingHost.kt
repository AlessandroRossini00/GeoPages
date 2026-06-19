package it.unipi.a.rossini6.geopages.ui.common
/**
 * Contratto che contiene modelli ed eventi UI condivisi tra schermate.
 * Permette di cambiare implementazione senza modificare use case e ViewModel.
 */
interface GlobalLoadingHost {
    fun showGlobalLoading(message: String)
    fun showGlobalLoadingImmediately(message: String)
    fun hideGlobalLoading()
    fun isGlobalLoadingVisible(): Boolean
    fun popBackStackWithGlobalLoading(message: String)
}
