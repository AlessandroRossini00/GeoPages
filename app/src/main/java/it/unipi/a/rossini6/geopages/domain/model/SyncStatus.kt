package it.unipi.a.rossini6.geopages.domain.model

/**
 * Stato aggregato della sincronizzazione offline-first.
 *
 * Il modello è intenzionalmente compatto: la UI deve sapere se ci sono operazioni
 * locali ancora da inviare, se il dispositivo è offline e se un refresh remoto è già
 * in corso. I dettagli dei singoli record pendenti restano nel layer data.
 *
 * @property pendingCount numero aggregato di record locali ancora da sincronizzare
 * @property isOffline `true` quando la connettività validata non è disponibile
 * @property isRefreshing `true` quando è già in corso un refresh remoto
 * @sideEffects nessuno; modello immutabile
 * @threadSafety sicuro da condividere tra coroutine perché immutabile
 */
data class SyncStatus(
    val pendingCount: Int = 0,
    val isOffline: Boolean = false,
    val isRefreshing: Boolean = false,
)
