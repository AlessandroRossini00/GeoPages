package it.unipi.a.rossini6.geopages.ui.favorites

import it.unipi.a.rossini6.geopages.ui.common.SyncStatusUiModel
/**
 * Stato immutabile osservato dalla schermata: raccoglie dati, loading ed eventuali errori.
 */
data class FavoritesUiState(
    val isLoading: Boolean = false,
    val pages: List<FavoritePageUiModel> = emptyList(),
    val syncStatus: SyncStatusUiModel = SyncStatusUiModel(),
    val errorMessage: String? = null,
)
