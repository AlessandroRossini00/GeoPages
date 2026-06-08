package it.unipi.a.rossini6.geopages.ui.creatediary

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.unipi.a.rossini6.geopages.core.location.LocationResult
import it.unipi.a.rossini6.geopages.core.location.LocationService
import it.unipi.a.rossini6.geopages.core.location.UserLocation
import it.unipi.a.rossini6.geopages.core.utils.IdGenerator
import it.unipi.a.rossini6.geopages.domain.model.Diary
import it.unipi.a.rossini6.geopages.domain.model.UserProfile
import it.unipi.a.rossini6.geopages.domain.usecase.auth.CreateLocalUserUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.GetCurrentUserUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.diary.CanCreateDiaryHereUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.diary.CreateDiaryUseCase
import kotlinx.coroutines.launch

class CreateDiaryViewModel(
    private val locationService: LocationService,
    private val getCurrentUser: GetCurrentUserUseCase,
    private val createLocalUser: CreateLocalUserUseCase,
    private val canCreateDiaryHere: CanCreateDiaryHereUseCase,
    private val createDiary: CreateDiaryUseCase,
) : ViewModel() {

    private var currentLocation: UserLocation? = null
    private var pendingCoverImageUri: String? = null

    private val _uiState = MutableLiveData(CreateDiaryUiState())
    val uiState: LiveData<CreateDiaryUiState> = _uiState

    fun loadCurrentLocation() {
        viewModelScope.launch {
            _uiState.value = currentState().copy(isLoading = true, errorMessage = null)
            when (val result = locationService.getCurrentLocation()) {
                is LocationResult.Success -> {
                    currentLocation = result.location
                    checkCreationAvailability(result.location)
                    createDiaryIfReady()
                }

                LocationResult.PermissionMissing -> showLocationError(
                    "Permesso posizione necessario per creare un diario qui.",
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

    fun onLocationPermissionDenied() {
        showLocationError("Permesso posizione necessario per creare un diario qui.")
    }

    fun createDiaryWithCover(coverImageUri: String) {
        pendingCoverImageUri = coverImageUri
        createDiaryIfReady()
    }

    private fun createDiaryIfReady() {
        if (_uiState.value?.isLoading == true) return

        val coverImageUri = pendingCoverImageUri ?: return
        val location = currentLocation ?: return

        viewModelScope.launch {
            _uiState.value = currentState().copy(isLoading = true, errorMessage = null)

            try {
                if (!canCreateDiaryHere(location.latitude, location.longitude)) {
                    _uiState.value = currentState().copy(
                        isLoading = false,
                        canCreateDiaryHere = false,
                        errorMessage = "Esiste già un diario troppo vicino a questa posizione.",
                    )
                    return@launch
                }

                val user = getOrCreateLocalUser()
                val diary = Diary(
                    id = IdGenerator.generateId(),
                    createdBy = user.id,
                    coverImageUri = coverImageUri,
                    latitude = location.latitude,
                    longitude = location.longitude,
                    address = null,
                    createdAt = System.currentTimeMillis(),
                )

                val wasCreated = createDiary(diary)
                _uiState.value = if (wasCreated) {
                    pendingCoverImageUri = null
                    currentState().copy(
                        isLoading = false,
                        canCreateDiaryHere = true,
                        createdDiaryId = diary.id,
                    )
                } else {
                    currentState().copy(
                        isLoading = false,
                        errorMessage = "Non e' stato possibile creare il diario.",
                    )
                }
            } catch (error: Exception) {
                _uiState.value = currentState().copy(
                    isLoading = false,
                    errorMessage = error.message ?: "Errore durante la creazione del diario.",
                )
            }
        }
    }

    fun onNavigationHandled() {
        _uiState.value = currentState().copy(createdDiaryId = null)
    }

    private suspend fun checkCreationAvailability(location: UserLocation) {
        try {
            _uiState.value = currentState().copy(
                latitude = location.latitude,
                longitude = location.longitude,
                accuracyMeters = location.accuracyMeters,
                positionText = formatPosition(location),
                isLoading = false,
                canCreateDiaryHere = canCreateDiaryHere(location.latitude, location.longitude),
            )
        } catch (error: Exception) {
            _uiState.value = currentState().copy(
                latitude = location.latitude,
                longitude = location.longitude,
                accuracyMeters = location.accuracyMeters,
                positionText = formatPosition(location),
                isLoading = false,
                errorMessage = error.message ?: "Errore durante il controllo della posizione.",
            )
        }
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

    private fun currentState(): CreateDiaryUiState =
        _uiState.value ?: CreateDiaryUiState()

    private fun showLocationError(message: String) {
        _uiState.value = currentState().copy(
            isLoading = false,
            canCreateDiaryHere = false,
            errorMessage = message,
        )
    }

    private fun formatPosition(location: UserLocation): String {
        val accuracyText = location.accuracyMeters?.let { " circa ${it.toInt()} m" } ?: "accuratezza n.d."
        return "Coordinate: %.5f, %.5f ($accuracyText)".format(
            location.latitude,
            location.longitude,
        )
    }
}
