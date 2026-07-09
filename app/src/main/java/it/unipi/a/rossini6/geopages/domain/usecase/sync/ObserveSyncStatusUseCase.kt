package it.unipi.a.rossini6.geopages.domain.usecase.sync

import it.unipi.a.rossini6.geopages.core.network.NetworkMonitor
import it.unipi.a.rossini6.geopages.domain.model.SyncStatus
import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * Costruisce lo stato di sincronizzazione osservabile dalla UI.
 *
 * Il use case combina tre segnali distinti: quanti record locali sono ancora pendenti,
 * se il dispositivo è online e se un refresh remoto è già in corso. In questo modo i
 * ViewModel ricevono un solo modello di stato senza conoscere repository, rete e worker.
 *
 * @param diaryRepository repository che espone il conteggio aggregato dei record pendenti
 * @param networkMonitor osservatore della connettività validata del dispositivo
 * @sideEffects nessuno finché il Flow restituito non viene raccolto
 * @threadSafety stateless; sicuro da condividere tra ViewModel/coroutine
 */
class ObserveSyncStatusUseCase(
    private val diaryRepository: DiaryRepository,
    private val networkMonitor: NetworkMonitor,
) {
    /**
     * Osserva lo stato di sincronizzazione corrente.
     *
     * Il Flow emette ogni volta che cambia uno dei tre segnali di origine: pending locali,
     * connettività o refresh in corso.
     *
     * @param isRefreshing stream controllato dal chiamante che indica se un refresh remoto è attivo
     * @return stream di `SyncStatus` pronto per la UI
     * @sideEffects nessuno oltre alla raccolta dei Flow sorgente
     * @threadSafety sicuro per più collector; la concorrenza è gestita dai Flow sorgente
     */
    operator fun invoke(isRefreshing: Flow<Boolean>): Flow<SyncStatus> =
        combine(
            diaryRepository.observePendingSyncCount(),
            networkMonitor.isOnline,
            isRefreshing,
        ) { pendingCount, isOnline, refreshing ->
            SyncStatus(
                pendingCount = pendingCount,
                isOffline = !isOnline,
                isRefreshing = refreshing,
            )
        }
}
