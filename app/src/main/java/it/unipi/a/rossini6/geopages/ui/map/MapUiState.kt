package it.unipi.a.rossini6.geopages.ui.map

import it.unipi.a.rossini6.geopages.ui.common.SyncStatusUiModel
/**
 * Stato immutabile osservato dalla schermata: raccoglie dati, loading ed eventuali errori.
 */
data class MapUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val markers: List<DiaryMarkerUiModel> = emptyList(),
    val pendingSyncCount: Int = 0,
    val syncStatus: SyncStatusUiModel = SyncStatusUiModel(),
    val errorMessage: String? = null
)
