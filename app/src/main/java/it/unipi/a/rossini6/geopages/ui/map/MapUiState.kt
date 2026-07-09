package it.unipi.a.rossini6.geopages.ui.map

import it.unipi.a.rossini6.geopages.ui.common.SyncStatusUiModel

/**
 * Stato renderizzato dalla schermata mappa.
 *
 * Aggrega marker, loading, sincronizzazione ed errori in un solo oggetto osservabile. Il
 * Fragment usa questo stato per aggiornare Google Maps e i controlli XML senza interrogare
 * direttamente use case o repository.
 *
 * @property isLoading indica il caricamento iniziale della schermata
 * @property isRefreshing indica un refresh remoto dei diari in corso
 * @property markers marker già filtrati e formattati per Google Maps
 * @property pendingSyncCount numero di elementi locali ancora da sincronizzare
 * @property syncStatus stato UI della sincronizzazione offline-first
 * @property errorMessage messaggio non bloccante da mostrare all'utente
 * @sideEffects nessuno; stato immutabile
 * @threadSafety sicuro da condividere perché immutabile
 */
data class MapUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val markers: List<DiaryMarkerUiModel> = emptyList(),
    val pendingSyncCount: Int = 0,
    val syncStatus: SyncStatusUiModel = SyncStatusUiModel(),
    val errorMessage: String? = null,
)
