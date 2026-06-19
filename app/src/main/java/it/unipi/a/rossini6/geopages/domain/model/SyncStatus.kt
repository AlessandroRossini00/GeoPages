package it.unipi.a.rossini6.geopages.domain.model
/**
 * Modello di dominio Sync Status: rappresenta dati puliti usati da use case e UI.
 */
data class SyncStatus(
    val pendingCount: Int = 0,
    val isOffline: Boolean = false,
    val isRefreshing: Boolean = false,
)
