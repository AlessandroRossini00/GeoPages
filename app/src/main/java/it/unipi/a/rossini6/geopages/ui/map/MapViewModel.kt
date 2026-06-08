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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class MapViewModel(
    diaryRepository: DiaryRepository,
    private val refreshDiaries: RefreshDiariesUseCase,
) : ViewModel() {
    private val userLocation = MutableStateFlow<UserLocation?>(null)

    val uiState: LiveData<MapUiState> = combine(
        diaryRepository.getDiaries(),
        userLocation,
        diaryRepository.observePendingSyncCount(),
    ) { diaries, location, pendingSyncCount ->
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
                pendingSyncCount = pendingSyncCount,
            )
        }
        .catch { error ->
            emit(MapUiState(errorMessage = error.message))
        }
        .asLiveData()

    init {
        viewModelScope.launch {
            refreshDiaries()
        }
    }

    fun setUserLocation(location: UserLocation) {
        userLocation.value = location
    }

    private fun formatDistance(distanceMeters: Double): String =
        if (distanceMeters < 1000) {
            "${distanceMeters.toInt()} m da te"
        } else {
            "%.1f km da te".format(distanceMeters / 1000)
        }
}
