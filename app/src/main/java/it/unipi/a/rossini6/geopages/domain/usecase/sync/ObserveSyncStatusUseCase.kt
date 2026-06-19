package it.unipi.a.rossini6.geopages.domain.usecase.sync

import it.unipi.a.rossini6.geopages.core.network.NetworkMonitor
import it.unipi.a.rossini6.geopages.domain.model.SyncStatus
import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
/**
 * Use case che racchiude una regola applicativa riusabile dai ViewModel.
 * I ViewModel lo usano per non duplicare regole applicative nella UI.
 */
class ObserveSyncStatusUseCase(
    private val diaryRepository: DiaryRepository,
    private val networkMonitor: NetworkMonitor,
) {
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
