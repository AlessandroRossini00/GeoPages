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
 * ViewModel della schermata mappa.
 *
 * Combina diari locali, posizione utente, refresh remoto e stato sync in marker pronti per
 * Google Maps. La creazione del diario resta coordinata qui perché dipende da regole di
 * dominio, utente corrente e posizione verificata prima dello scatto della cover.
 *
 * @param diaryRepository repository osservabile dei diari disponibili localmente
 * @param refreshDiaries use case per allineare i diari vicini dalla sorgente remota
 * @param getOrCreateLocalUser use case per garantire un autore locale valido
 * @param canCreateDiaryHere use case per applicare la distanza minima tra diari
 * @param createDiary use case per salvare il nuovo diario
 * @param observeSyncStatus use case per esporre lo stato offline-first alla UI
 * @sideEffects avvia refresh remoti best-effort ed emette eventi one-shot verso il Fragment
 * @threadSafety le mutazioni avvengono nel `viewModelScope`; osservare da lifecycle owner UI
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
                // alla posizione nota dell'utente, evitando una UI troppo affollata.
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

    /**
     * Aggiorna la posizione usata per filtrare marker e decidere quando fare refresh remoto.
     *
     * Il refresh remoto viene richiesto solo dopo uno spostamento significativo: la posizione
     * GPS può oscillare anche da fermi e non deve generare richieste continue.
     *
     * @param location ultima posizione utente disponibile
     * @sideEffects aggiorna lo stato posizione e può avviare un refresh remoto best-effort
     * @threadSafety chiamare dal main thread UI
     */
    fun setUserLocation(location: UserLocation) {
        userLocation.value = location

        val previousRefreshLocation = lastRefreshLocation
        // Scarichiamo diari remoti solo se l'utente si è spostato abbastanza:
        // così muovere leggermente la mappa/posizione non scatena refresh continui.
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

    /**
     * Registra il completamento del primo caricamento visivo della mappa.
     *
     * Il Fragment usa questo flag per non riproporre il loader globale dopo il primo frame
     * utile della mappa.
     *
     * @sideEffects aggiorna un flag di stato del ViewModel
     * @threadSafety chiamare dal main thread UI
     */
    fun markInitialMapLoaded() {
        hasCompletedInitialMapLoad = true
    }

    /**
     * Avvia il flusso di creazione diario dalla posizione corrente.
     *
     * Prima di aprire la camera viene verificata la distanza minima da altri diari. Solo dopo
     * questa verifica viene emesso l'evento per scattare la cover obbligatoria.
     *
     * @param location posizione fresca ottenuta dal servizio di localizzazione
     * @sideEffects può emettere apertura camera, dialog di blocco o messaggi di errore
     * @threadSafety chiamare dal main thread UI
     */
    fun onCreateDiaryClicked(location: UserLocation) {
        viewModelScope.launch {
            try {
                if (ALLOW_NEARBY_DIARY_CREATION_FOR_CAMERA_TEST ||
                    canCreateDiaryHere(location.latitude, location.longitude)
                ) {
                    // La posizione viene congelata prima di aprire la camera:
                    // il diario verrà creato nel punto verificato, non in uno successivo.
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

    /**
     * Crea il diario dopo lo scatto della cover.
     *
     * Usa la posizione congelata prima della camera per evitare che un aggiornamento GPS
     * successivo sposti il diario rispetto al punto che l'utente ha confermato.
     *
     * @param coverImageUri URI della foto di copertina associata al diario
     * @sideEffects salva il diario e può emettere messaggi o dialog di errore
     * @threadSafety chiamare dal main thread UI
     */
    fun createDiaryFromCover(coverImageUri: String) {
        val location = pendingDiaryCreationLocation ?: userLocation.value
        if (location == null) {
            emitMessage("Posizione non disponibile. Attendi il GPS e riprova.")
            return
        }

        viewModelScope.launch {
            try {
                // Ricontrollo finale: se mentre la camera era aperta è comparso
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
                    _events.emit(MapUiEvent.ShowMessage("Non è stato possibile creare il diario."))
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

    /**
     * Allinea i diari vicini dalla sorgente remota senza bloccare i dati locali.
     *
     * Il refresh è best-effort: se fallisce, l'errore viene esposto come messaggio ma la mappa
     * continua a usare i diari già presenti nel database locale.
     *
     * @param location posizione usata come centro della ricerca remota
     * @sideEffects aggiorna flag di refresh, errore UI e cache locale tramite use case
     * @threadSafety chiamata da coroutine del ViewModel
     */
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

    /**
     * Emette un messaggio one-shot verso il Fragment.
     *
     * @param message testo già pronto per l'utente
     * @sideEffects pubblica un evento nel flusso `events`
     * @threadSafety chiamabile dal ViewModel; emissione eseguita nel `viewModelScope`
     */
    private fun emitMessage(message: String) {
        viewModelScope.launch {
            _events.emit(MapUiEvent.ShowMessage(message))
        }
    }

    /**
     * Formatta una distanza in metri o chilometri per la info window del marker.
     *
     * @param distanceMeters distanza calcolata tra utente e diario
     * @return testo breve adatto alla mappa
     * @sideEffects nessuno
     * @threadSafety stateless
     */
    private fun formatDistance(distanceMeters: Double): String =
        if (distanceMeters < 1000) {
            "${distanceMeters.toInt()} m da te"
        } else {
            "%.1f km da te".format(distanceMeters / 1000)
        }

    private companion object {
        /**
         * Spostamento minimo prima di richiedere un nuovo refresh remoto dei diari vicini.
         */
        const val MIN_REFRESH_DISTANCE_METERS = 100.0

        /**
         * Messaggio condiviso quando la distanza minima tra diari blocca la creazione.
         */
        const val DIARY_TOO_CLOSE_MESSAGE = "Esiste già un diario troppo vicino a questa posizione."

        /**
         * Interruttore locale per test manuali della camera senza alterare la regola di dominio.
         */
        const val ALLOW_NEARBY_DIARY_CREATION_FOR_CAMERA_TEST = false
    }
}
