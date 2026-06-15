package it.unipi.a.rossini6.geopages.domain.model

data class SyncStatus(
    val pendingCount: Int = 0,
    val isOffline: Boolean = false,
    val isRefreshing: Boolean = false,
)
