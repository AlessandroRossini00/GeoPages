package it.unipi.a.rossini6.geopages.ui.common

interface GlobalLoadingHost {
    fun showGlobalLoading(message: String)
    fun showGlobalLoadingImmediately(message: String)
    fun hideGlobalLoading()
    fun isGlobalLoadingVisible(): Boolean
    fun popBackStackWithGlobalLoading(message: String)
}
