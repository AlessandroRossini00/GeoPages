package it.unipi.a.rossini6.geopages.ui.map

import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import it.unipi.a.rossini6.geopages.core.constants.AppConstants
import it.unipi.a.rossini6.geopages.core.location.DistanceCalculator
import it.unipi.a.rossini6.geopages.core.location.UserLocation
import it.unipi.a.rossini6.geopages.core.utils.IdGenerator
import it.unipi.a.rossini6.geopages.domain.model.Diary
import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository
import it.unipi.a.rossini6.geopages.domain.usecase.auth.GetOrCreateLocalUserUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.diary.CanCreateDiaryHereUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.diary.CreateDiaryUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.diary.RefreshDiariesUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.sync.ObserveSyncStatusUseCase
import it.unipi.a.rossini6.geopages.ui.common.toUiModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
/**
 * ViewModel che gestisce mappa, marker e creazione diario dalla posizione corrente.
 * Prepara UiState/UiEvent e mantiene la logica fuori dal Fragment.
 */
class MapViewModel(
    diaryRepository: DiaryRepository,
    private val refreshDiaries: RefreshDiariesUseCase,
    private val getOrCreateLocalUser: GetOrCreateLocalUserUseCase,
    private val canCreateDiaryHere: CanCreateDiaryHereUseCase,
    private val createDiary: CreateDiaryUseCase,
    observeSyncStatus: ObserveSyncStatusUseCase,
) : ViewModel() {
    private val userLocation = MutableStateFlow<UserLocation?>(null)
    private val isRefreshing = MutableStateFlow(false)
    private val refreshError = MutableStateFlow<String?>(null)
    private var lastRefreshLocation: UserLocation? = null
    private var pendingDiaryCreationLocation: UserLocation? = null
    var hasCompletedInitialMapLoad: Boolean = false
        private set
    private val _events = MutableSharedFlow<MapUiEvent>()
    val events: SharedFlow<MapUiEvent> = _events.asSharedFlow()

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
                // La mappa mostra solo i diari nel raggio configurato rispetto
                // alla posizione nota dell utente, evitando una UI troppo affollata.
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
        // Scarichiamo diari remoti solo se l utente si e spostato abbastanza:
        // cosi muovere leggermente la mappa/posizione non scatena refresh continui.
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

    fun onCreateDiaryClicked(location: UserLocation) {
        viewModelScope.launch {
            try {
                if (ALLOW_NEARBY_DIARY_CREATION_FOR_CAMERA_TEST ||
                    canCreateDiaryHere(location.latitude, location.longitude)
                ) {
                    // La posizione viene congelata prima di aprire la camera:
                    // il diario verra creato nel punto verificato, non in uno successivo.
                    pendingDiaryCreationLocation = location
                    _events.emit(MapUiEvent.OpenDiaryCoverCamera)
                } else {
                    _events.emit(MapUiEvent.ShowDiaryTooCloseDialog(DIARY_TOO_CLOSE_MESSAGE))
                }
            } catch (error: Exception) {
                _events.emit(
                    MapUiEvent.ShowMessage(
                        error.message ?: "Errore durante il controllo della posizione.",
                    ),
                )
            }
        }
    }

    fun createDiaryFromCover(coverImageUri: String) {
        val location = pendingDiaryCreationLocation ?: userLocation.value
        if (location == null) {
            emitMessage("Posizione non disponibile. Attendi il GPS e riprova.")
            return
        }

        viewModelScope.launch {
            try {
                // Ricontrollo finale: se mentre la camera era aperta e comparso
                // un diario vicino, evitiamo comunque la creazione duplicata.
                if (!ALLOW_NEARBY_DIARY_CREATION_FOR_CAMERA_TEST &&
                    !canCreateDiaryHere(location.latitude, location.longitude)
                ) {
                    pendingDiaryCreationLocation = null
                    _events.emit(MapUiEvent.ShowDiaryTooCloseDialog(DIARY_TOO_CLOSE_MESSAGE))
                    return@launch
                }

                val user = getOrCreateLocalUser()
                val wasCreated = createDiary(
                    Diary(
                        id = IdGenerator.generateId(),
                        createdBy = user.id,
                        coverImageUri = coverImageUri,
                        latitude = location.latitude,
                        longitude = location.longitude,
                        address = null,
                        createdAt = System.currentTimeMillis(),
                    ),
                )
                if (wasCreated) {
                    pendingDiaryCreationLocation = null
                    _events.emit(MapUiEvent.ShowMessage("Diario creato."))
                } else {
                    _events.emit(MapUiEvent.ShowMessage("Non e stato possibile creare il diario."))
                }
            } catch (error: Exception) {
                pendingDiaryCreationLocation = null
                _events.emit(
                    MapUiEvent.ShowMessage(
                        error.message ?: "Errore durante la creazione del diario.",
                    ),
                )
            }
        }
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

    private fun emitMessage(message: String) {
        viewModelScope.launch {
            _events.emit(MapUiEvent.ShowMessage(message))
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
        const val DIARY_TOO_CLOSE_MESSAGE = "Esiste gia un diario troppo vicino a questa posizione."
        const val ALLOW_NEARBY_DIARY_CREATION_FOR_CAMERA_TEST = false
    }
}
