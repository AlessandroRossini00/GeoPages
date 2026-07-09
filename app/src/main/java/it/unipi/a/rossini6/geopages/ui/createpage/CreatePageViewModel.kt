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
import it.unipi.a.rossini6.geopages.domain.usecase.auth.GetOrCreateLocalUserUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.diary.GetDiaryByIdUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.page.AddDiaryPageUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.page.CanWritePageHereUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.page.HasUserWrittenTodayUseCase
import it.unipi.a.rossini6.geopages.ui.common.UiEvent
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

/**
 * ViewModel della schermata di creazione pagina.
 *
 * Coordina caricamento del diario, rilevamento posizione, calcolo delle regole di
 * scrittura e salvataggio. Il Fragment gestisce solo input, permessi e media Android.
 *
 * @param diaryId identificativo del diario ricevuto dalla Navigation
 * @param locationService servizio di posizione usato per verificare la vicinanza al diario
 * @param getOrCreateLocalUser use case per ottenere l'autore locale della pagina
 * @param getDiaryById use case per caricare il diario di destinazione
 * @param canWritePageHere use case che applica la regola geografica
 * @param hasUserWrittenToday use case che applica la regola una pagina al giorno
 * @param addDiaryPage use case che valida e salva la pagina
 * @sideEffects aggiorna `uiState`, emette `UiEvent` e può salvare una pagina tramite use case
 * @threadSafety le mutazioni di stato avvengono nel `viewModelScope`; usare dal main thread UI
 */
class CreatePageViewModel(
    private val diaryId: String?,
    private val locationService: LocationService,
    private val getOrCreateLocalUser: GetOrCreateLocalUserUseCase,
    private val getDiaryById: GetDiaryByIdUseCase,
    private val canWritePageHere: CanWritePageHereUseCase,
    private val hasUserWrittenToday: HasUserWrittenTodayUseCase,
    private val addDiaryPage: AddDiaryPageUseCase,
) : ViewModel() {

    private var diary: Diary? = null
    private var userLocation: UserLocation? = null

    private val _uiState = MutableLiveData(CreatePageUiState(diaryId = diaryId))
    val uiState: LiveData<CreatePageUiState> = _uiState

    private val _events = MutableSharedFlow<UiEvent>()
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    init {
        loadDiary()
    }

    /**
     * Recupera la migliore posizione disponibile e aggiorna le regole di scrittura.
     *
     * Usa prima l'ultima posizione nota per rendere la schermata reattiva, poi tenta un
     * aggiornamento corrente in background per migliorare accuratezza e distanza mostrata.
     *
     * @sideEffects legge la posizione, aggiorna `uiState` e può ricalcolare le regole
     * @threadSafety avvia lavoro nel `viewModelScope`
     */
    fun loadBestAvailableLocation() {
        viewModelScope.launch {
            val loadedDiary = diary
            if (loadedDiary == null) {
                _uiState.value = currentState().copy(errorMessage = "Diario non trovato.")
                return@launch
            }

            when (val lastKnownResult = locationService.getLastKnownLocation()) {
                is LocationResult.Success -> {
                    // Mostriamo subito la UI usando l'ultima posizione nota,
                    // poi aggiorniamo in background per ridurre la sensazione di attesa.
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

    /**
     * Aggiorna la posizione corrente senza bloccare la prima renderizzazione della schermata.
     *
     * Gli errori sono ignorati perché la UI ha già una posizione fallback o un errore
     * esplicito dal primo tentativo.
     */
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

    /**
     * Gestisce il rifiuto del permesso posizione.
     *
     * @sideEffects aggiorna `uiState` con uno stato bloccante per la scrittura
     * @threadSafety usare dal main thread UI
     */
    fun onLocationPermissionDenied() {
        showLocationError("Permesso posizione necessario per scrivere una pagina.")
    }

    /**
     * Aggiorna il testo della pagina inserito dall'utente.
     *
     * @param text testo corrente del campo editor
     * @sideEffects aggiorna `uiState`
     * @threadSafety usare dal main thread UI
     */
    fun onTextChanged(text: String) {
        _uiState.value = currentState().copy(text = text, errorMessage = null)
    }

    /**
     * Aggiorna l'immagine opzionale associata alla pagina.
     *
     * @param imageUri URI prodotto dalla schermata CameraX interna
     * @sideEffects aggiorna `uiState`
     * @threadSafety usare dal main thread UI
     */
    fun onImageCaptured(imageUri: String) {
        _uiState.value = currentState().copy(imageUri = imageUri, errorMessage = null)
    }

    /**
     * Aggiorna l'audio opzionale registrato per la pagina.
     *
     * @param audioUri URI prodotto da `AudioRecorder`
     * @sideEffects aggiorna `uiState`
     * @threadSafety usare dal main thread UI
     */
    fun onAudioRecorded(audioUri: String) {
        _uiState.value = currentState().copy(audioUri = audioUri, errorMessage = null)
    }

    /**
     * Valida lo stato corrente e salva la pagina.
     *
     * Le validazioni immediate danno feedback rapido alla UI; il use case `AddDiaryPage`
     * resta comunque l'autorità finale sulle regole di dominio.
     *
     * @sideEffects può creare utente locale, salvare pagina ed emettere `SaveCompleted`
     * @threadSafety evita invii multipli tramite `isSaving`; concorrenza storage gestita dai use case/repository
     */
    fun savePage() {
        val state = currentState()
        val currentDiary = diary ?: run {
            _uiState.value = state.copy(errorMessage = "Diario non trovato.")
            return
        }

        if (state.isSaving || state.isLoading) return

        // Validazioni lato UI prima di costruire il modello: danno feedback
        // immediato e riducono chiamate inutili agli use case.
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
                // La data pagina è separata da createdAt: serve per applicare
                // il vincolo "una pagina al giorno" indipendentemente dall'ora.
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
                    _events.emit(UiEvent.SaveCompleted)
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

    /**
     * Carica il diario di destinazione e inizializza i dati visualizzati nella schermata.
     *
     * Senza diario non è possibile calcolare distanza, regole di scrittura o salvataggio.
     */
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

    /**
     * Ricalcola le regole di scrittura usando diario, utente e posizione correnti.
     *
     * Aggiorna in un solo punto distanza, disponibilità e stato di loading per evitare
     * schermate incoerenti tra posizione e messaggi di disponibilità.
     */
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
            distanceText = formatDistance(distanceMeters),
            isLoading = false,
            isSaving = false,
            canWritePageHere = canWrite,
            hasUserWrittenToday = hasWrittenToday,
            errorMessage = errorMessage,
        )
    }

    private fun currentState(): CreatePageUiState =
        _uiState.value ?: CreatePageUiState(diaryId = diaryId)

    /**
     * Porta la schermata in uno stato non salvabile a causa della posizione.
     */
    private fun showLocationError(message: String) {
        _uiState.value = currentState().copy(
            isLoading = false,
            isSaving = false,
            canWritePageHere = false,
            errorMessage = message,
        )
    }

    /**
     * Formatta la distanza dal diario in metri o chilometri per la UI.
     */
    private fun formatDistance(distanceMeters: Double): String =
        if (distanceMeters < 1000) {
            "${distanceMeters.toInt()} m da te"
        } else {
            "%.1f km da te".format(distanceMeters / 1000)
        }

}
