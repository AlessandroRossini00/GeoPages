package it.unipi.a.rossini6.geopages.ui.favorites

import it.unipi.a.rossini6.geopages.ui.common.SyncStatusUiModel

/**
 * Stato renderizzato dalla schermata Preferiti.
 *
 * Raccoglie lista, caricamento, sincronizzazione ed eventuale errore in un oggetto unico per
 * mantenere Compose deterministica: a parità di stato la UI produce sempre la stessa vista.
 *
 * @property isLoading indica il caricamento iniziale dei preferiti
 * @property pages pagine preferite già convertite in modelli UI
 * @property syncStatus stato UI della sincronizzazione offline-first
 * @property errorMessage errore non bloccante da mostrare al posto dello stato vuoto
 * @sideEffects nessuno; stato immutabile
 * @threadSafety sicuro da condividere perché immutabile
 */
data class FavoritesUiState(
    val isLoading: Boolean = false,
    val pages: List<FavoritePageUiModel> = emptyList(),
    val syncStatus: SyncStatusUiModel = SyncStatusUiModel(),
    val errorMessage: String? = null,
)
