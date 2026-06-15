package it.unipi.a.rossini6.geopages.ui.map

import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import it.unipi.a.rossini6.geopages.core.constants.AppConstants
import it.unipi.a.rossini6.geopages.core.location.DistanceCalculator
import it.unipi.a.rossini6.geopages.core.location.UserLocation
import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository
import it.unipi.a.rossini6.geopages.domain.usecase.diary.RefreshDiariesUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.sync.ObserveSyncStatusUseCase
import it.unipi.a.rossini6.geopages.ui.common.toUiModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class MapViewModel(
    diaryRepository: DiaryRepository,
    private val refreshDiaries: RefreshDiariesUseCase,
    observeSyncStatus: ObserveSyncStatusUseCase,
) : ViewModel() {
    private val userLocation = MutableStateFlow<UserLocation?>(null)
    private val isRefreshing = MutableStateFlow(false)
    private val refreshError = MutableStateFlow<String?>(null)
    private var lastRefreshLocation: UserLocation? = null
    var hasCompletedInitialMapLoad: Boolean = false
        private set

    val uiState: LiveData<MapUiState> = combine(
        diaryRepository.getDiaries(),
        userLocation,
        observeSyncStatus(isRefreshing),
        isRefreshing,
        refreshError,
    ) { diaries, location, syncStatus, isRefreshing, refreshError ->
            val nearbyDiaries = if (location == null) {
                diaries
            } else {
                diaries.filter { diary ->
                    DistanceCalculator.distanceMeters(
                        startLatitude = location.latitude,
                        startLongitude = location.longitude,
                        endLatitude = diary.latitude,
                        endLongitude = diary.longitude,
                    ) <= AppConstants.DIARY_SEARCH_RADIUS_METERS
                }
            }
            MapUiState(
                isLoading = false,
                isRefreshing = isRefreshing,
                markers = nearbyDiaries.mapIndexed { index, diary ->
                    val distanceText = location?.let {
                        val distanceMeters = DistanceCalculator.distanceMeters(
                            startLatitude = it.latitude,
                            startLongitude = it.longitude,
                            endLatitude = diary.latitude,
                            endLongitude = diary.longitude,
                        )
                        formatDistance(distanceMeters)
                    }
                    DiaryMarkerUiModel(
                        diaryId = diary.id,
                        title = diary.address ?: "Diario ${index + 1}",
                        subtitle = distanceText ?: "%.5f, %.5f".format(diary.latitude, diary.longitude),
                        coverImageUri = diary.coverImageUri,
                        latitude = diary.latitude,
                        longitude = diary.longitude,
                    )
                },
                pendingSyncCount = syncStatus.pendingCount,
                syncStatus = syncStatus.toUiModel(),
                errorMessage = refreshError,
            )
        }
        .catch { error ->
            emit(MapUiState(errorMessage = error.message))
        }
        .asLiveData()

    fun setUserLocation(location: UserLocation) {
        userLocation.value = location

        val previousRefreshLocation = lastRefreshLocation
        val shouldRefresh = previousRefreshLocation == null ||
            DistanceCalculator.distanceMeters(
                startLatitude = previousRefreshLocation.latitude,
                startLongitude = previousRefreshLocation.longitude,
                endLatitude = location.latitude,
                endLongitude = location.longitude,
            ) >= MIN_REFRESH_DISTANCE_METERS

        if (shouldRefresh) {
            lastRefreshLocation = location
            refreshRemoteDiaries(location)
        }
    }

    fun markInitialMapLoaded() {
        hasCompletedInitialMapLoad = true
    }

    private fun refreshRemoteDiaries(location: UserLocation) {
        if (isRefreshing.value) return

        viewModelScope.launch {
            isRefreshing.value = true
            refreshError.value = null
            try {
                refreshDiaries.nearby(
                    latitude = location.latitude,
                    longitude = location.longitude,
                    radiusMeters = AppConstants.DIARY_SEARCH_RADIUS_METERS,
                )
            } catch (error: Exception) {
                refreshError.value = error.message ?: "Errore durante il download dei diari."
            } finally {
                isRefreshing.value = false
            }
        }
    }

    private fun formatDistance(distanceMeters: Double): String =
        if (distanceMeters < 1000) {
            "${distanceMeters.toInt()} m da te"
        } else {
            "%.1f km da te".format(distanceMeters / 1000)
        }

    private companion object {
        const val MIN_REFRESH_DISTANCE_METERS = 100.0
    }
}
