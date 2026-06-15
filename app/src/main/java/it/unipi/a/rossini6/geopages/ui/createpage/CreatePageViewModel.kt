package it.unipi.a.rossini6.geopages.ui.createpage

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.unipi.a.rossini6.geopages.core.location.DistanceCalculator
import it.unipi.a.rossini6.geopages.core.location.LocationResult
import it.unipi.a.rossini6.geopages.core.location.LocationService
import it.unipi.a.rossini6.geopages.core.location.UserLocation
import it.unipi.a.rossini6.geopages.core.utils.DateUtils
import it.unipi.a.rossini6.geopages.core.utils.IdGenerator
import it.unipi.a.rossini6.geopages.domain.model.Diary
import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
import it.unipi.a.rossini6.geopages.domain.model.UserProfile
import it.unipi.a.rossini6.geopages.domain.usecase.auth.CreateLocalUserUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.GetCurrentUserUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.diary.GetDiaryByIdUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.page.AddDiaryPageUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.page.CanWritePageHereUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.page.HasUserWrittenTodayUseCase
import kotlinx.coroutines.launch

class CreatePageViewModel(
    private val diaryId: String?,
    private val locationService: LocationService,
    private val getCurrentUser: GetCurrentUserUseCase,
    private val createLocalUser: CreateLocalUserUseCase,
    private val getDiaryById: GetDiaryByIdUseCase,
    private val canWritePageHere: CanWritePageHereUseCase,
    private val hasUserWrittenToday: HasUserWrittenTodayUseCase,
    private val addDiaryPage: AddDiaryPageUseCase,
) : ViewModel() {

    private var diary: Diary? = null
    private var userLocation: UserLocation? = null

    private val _uiState = MutableLiveData(CreatePageUiState(diaryId = diaryId))
    val uiState: LiveData<CreatePageUiState> = _uiState

    private val _pageSaved = MutableLiveData<Boolean>()
    val pageSaved: LiveData<Boolean> = _pageSaved

    init {
        loadDiary()
    }

    fun loadBestAvailableLocation() {
        viewModelScope.launch {
            val loadedDiary = diary
            if (loadedDiary == null) {
                _uiState.value = currentState().copy(errorMessage = "Diario non trovato.")
                return@launch
            }

            when (val lastKnownResult = locationService.getLastKnownLocation()) {
                is LocationResult.Success -> {
                    val lastKnownLocation = lastKnownResult.location
                    userLocation = lastKnownLocation
                    refreshRules(loadedDiary)
                    refreshCurrentLocationInBackground(loadedDiary)
                    return@launch
                }

                LocationResult.PermissionMissing -> {
                    showLocationError("Permesso posizione necessario per scrivere una pagina.")
                    return@launch
                }

                LocationResult.ProviderDisabled -> {
                    showLocationError("Posizione disattivata. Attiva GPS o rete e riprova.")
                    return@launch
                }

                LocationResult.Unavailable -> Unit
            }

            _uiState.value = currentState().copy(isLoading = true, errorMessage = null)
            when (val result = locationService.getCurrentLocation()) {
                is LocationResult.Success -> {
                    userLocation = result.location
                    refreshRules(loadedDiary)
                }

                LocationResult.PermissionMissing -> showLocationError(
                    "Permesso posizione necessario per scrivere una pagina.",
                )

                LocationResult.ProviderDisabled -> showLocationError(
                    "Posizione disattivata. Attiva GPS o rete e riprova.",
                )

                LocationResult.Unavailable -> showLocationError(
                    "Posizione non disponibile. Spostati all'aperto o riprova tra poco.",
                )
            }
        }
    }

    private fun refreshCurrentLocationInBackground(loadedDiary: Diary) {
        viewModelScope.launch {
            when (val result = locationService.getCurrentLocation()) {
                is LocationResult.Success -> {
                    userLocation = result.location
                    refreshRules(loadedDiary)
                }

                LocationResult.PermissionMissing,
                LocationResult.ProviderDisabled,
                LocationResult.Unavailable -> Unit
            }
        }
    }

    fun onLocationPermissionDenied() {
        showLocationError("Permesso posizione necessario per scrivere una pagina.")
    }

    fun onTextChanged(text: String) {
        _uiState.value = currentState().copy(text = text, errorMessage = null)
    }

    fun onImageCaptured(imageUri: String) {
        _uiState.value = currentState().copy(imageUri = imageUri, errorMessage = null)
    }

    fun onAudioRecorded(audioUri: String) {
        _uiState.value = currentState().copy(audioUri = audioUri, errorMessage = null)
    }

    fun savePage() {
        val state = currentState()
        val currentDiary = diary ?: run {
            _uiState.value = state.copy(errorMessage = "Diario non trovato.")
            return
        }

        if (state.isSaving || state.isLoading) return

        when {
            state.canWritePageHere == false -> {
                _uiState.value = state.copy(errorMessage = "Devi essere vicino al diario per scrivere una pagina.")
                return
            }

            state.hasUserWrittenToday == true -> {
                _uiState.value = state.copy(errorMessage = "Hai gia scritto una pagina oggi in questo diario.")
                return
            }

            state.text.isBlank() -> {
                _uiState.value = state.copy(errorMessage = "Inserisci un testo per la pagina.")
                return
            }
        }

        viewModelScope.launch {
            _uiState.value = currentState().copy(isSaving = true, errorMessage = null)

            try {
                val location = userLocation
                if (location == null) {
                    _uiState.value = currentState().copy(
                        isSaving = false,
                        errorMessage = "Prima serve rilevare la posizione corrente.",
                    )
                    return@launch
                }

                val user = getOrCreateLocalUser()
                val page = DiaryPage(
                    id = IdGenerator.generateId(),
                    diaryId = currentDiary.id,
                    authorId = user.id,
                    pageDate = DateUtils.todayDateString(),
                    text = currentState().text.trim(),
                    imageUri = currentState().imageUri,
                    audioUri = currentState().audioUri,
                    createdAt = System.currentTimeMillis(),
                )

                val wasSaved = addDiaryPage(
                    page = page,
                    userLatitude = location.latitude,
                    userLongitude = location.longitude,
                )

                if (wasSaved) {
                    _uiState.value = currentState().copy(isSaving = false)
                    _pageSaved.value = true
                } else {
                    refreshRules(
                        loadedDiary = currentDiary,
                        errorMessage = "Non e' stato possibile salvare la pagina.",
                    )
                }
            } catch (error: Exception) {
                _uiState.value = currentState().copy(
                    isSaving = false,
                    errorMessage = error.message ?: "Errore durante il salvataggio della pagina.",
                )
            }
        }
    }

    fun onSaveNavigationHandled() {
        _pageSaved.value = false
    }

    private fun loadDiary() {
        viewModelScope.launch {
            _uiState.value = currentState().copy(isLoading = true, errorMessage = null)

            if (diaryId.isNullOrBlank()) {
                _uiState.value = CreatePageUiState(errorMessage = "Diario non trovato.")
                return@launch
            }

            try {
                val loadedDiary = getDiaryById(diaryId)
                if (loadedDiary == null) {
                    _uiState.value = CreatePageUiState(
                        diaryId = diaryId,
                        isLoading = false,
                        errorMessage = "Diario non trovato.",
                    )
                    return@launch
                }

                diary = loadedDiary
                _uiState.value = currentState().copy(
                    diaryId = loadedDiary.id,
                    diaryTitle = loadedDiary.address ?: "Diario del luogo",
                    positionText = "%.5f, %.5f".format(loadedDiary.latitude, loadedDiary.longitude),
                    distanceText = "Rilevamento posizione in corso...",
                    isLoading = false,
                )
            } catch (error: Exception) {
                _uiState.value = currentState().copy(
                    isLoading = false,
                    errorMessage = error.message ?: "Errore durante il caricamento del diario.",
                )
            }
        }
    }

    private suspend fun refreshRules(loadedDiary: Diary, errorMessage: String? = null) {
        val location = userLocation
        if (location == null) {
            showLocationError("Prima serve rilevare la posizione corrente.")
            return
        }

        val user = getOrCreateLocalUser()
        val canWrite = canWritePageHere(
            loadedDiary.id,
            location.latitude,
            location.longitude,
        )
        val hasWrittenToday = hasUserWrittenToday(loadedDiary.id, user.id)
        val distanceMeters = DistanceCalculator.distanceMeters(
            startLatitude = location.latitude,
            startLongitude = location.longitude,
            endLatitude = loadedDiary.latitude,
            endLongitude = loadedDiary.longitude,
        )

        _uiState.value = currentState().copy(
            diaryId = loadedDiary.id,
            diaryTitle = loadedDiary.address ?: "Diario del luogo",
            positionText = "%.5f, %.5f".format(loadedDiary.latitude, loadedDiary.longitude),
            distanceText = formatDistance(distanceMeters, location.accuracyMeters),
            isLoading = false,
            isSaving = false,
            canWritePageHere = canWrite,
            hasUserWrittenToday = hasWrittenToday,
            errorMessage = errorMessage,
        )
    }

    private suspend fun getOrCreateLocalUser(): UserProfile {
        val existingUser = getCurrentUser()
        if (existingUser != null) return existingUser

        val newUser = UserProfile(
            id = IdGenerator.generateId(),
            username = "Utente locale",
            fullName = null,
            birthDate = null,
            avatarUri = null,
            createdAt = System.currentTimeMillis(),
        )
        createLocalUser(newUser)
        return newUser
    }

    private fun currentState(): CreatePageUiState =
        _uiState.value ?: CreatePageUiState(diaryId = diaryId)

    private fun showLocationError(message: String) {
        _uiState.value = currentState().copy(
            isLoading = false,
            isSaving = false,
            canWritePageHere = false,
            errorMessage = message,
        )
    }

    private fun formatDistance(distanceMeters: Double, accuracyMeters: Float?): String {
        val distanceText = if (distanceMeters < 1000) {
            "${distanceMeters.toInt()} m da te"
        } else {
            "%.1f km da te".format(distanceMeters / 1000)
        }
        val accuracyText = accuracyMeters?.let { "accuratezza circa ${it.toInt()} m" } ?: "accuratezza n.d."
        return "$distanceText ($accuracyText)"
    }

}
