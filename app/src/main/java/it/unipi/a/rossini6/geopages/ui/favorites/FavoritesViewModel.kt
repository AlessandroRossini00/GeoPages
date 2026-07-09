package it.unipi.a.rossini6.geopages.ui.favorites

import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import it.unipi.a.rossini6.geopages.core.utils.DateUtils
import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
import it.unipi.a.rossini6.geopages.domain.usecase.auth.GetCurrentUserUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.GetUserProfileByIdUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.favorite.GetFavoritePagesUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.favorite.RefreshFavoritePagesUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.sync.ObserveSyncStatusUseCase
import it.unipi.a.rossini6.geopages.ui.common.toUiModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel della schermata Preferiti.
 *
 * Osserva i preferiti dell'utente corrente dalla sorgente locale e avvia refresh remoti
 * best-effort. La UI riceve solo `FavoritePageUiModel`, quindi non deve conoscere domain
 * model, repository o regole di sincronizzazione.
 *
 * @param getCurrentUser use case per identificare l'utente proprietario dei preferiti
 * @param getUserProfileById use case per mostrare nomi autore leggibili
 * @param getFavoritePages use case per osservare le pagine preferite locali
 * @param refreshFavoritePages use case per allineare i preferiti con la sorgente remota
 * @param observeSyncStatus use case per esporre lo stato offline-first alla UI
 * @sideEffects può avviare refresh remoti e aggiorna Flow interni di stato
 * @threadSafety le mutazioni avvengono nel `viewModelScope`; osservare da lifecycle owner UI
 */
class FavoritesViewModel(
    private val getCurrentUser: GetCurrentUserUseCase,
    private val getUserProfileById: GetUserProfileByIdUseCase,
    private val getFavoritePages: GetFavoritePagesUseCase,
    private val refreshFavoritePages: RefreshFavoritePagesUseCase,
    private val observeSyncStatus: ObserveSyncStatusUseCase,
) : ViewModel() {
    private val isRefreshing = MutableStateFlow(false)

    val uiState: LiveData<FavoritesUiState> = observeFavoritePages().asLiveData()

    init {
        refreshFavorites()
    }

    /**
     * Aggiorna la copia locale dei dati quando è disponibile una sorgente remota.
     *
     * Il refresh non blocca la lista locale: in assenza di rete, sessione o remoto disponibile,
     * la schermata continua a mostrare i dati già presenti in Room.
     *
     * @sideEffects aggiorna `isRefreshing` e può invocare il repository remoto tramite use case
     * @threadSafety può essere chiamata dal main thread; il lavoro asincrono vive nel `viewModelScope`
     */
    fun refreshFavorites() {
        if (isRefreshing.value) return
        viewModelScope.launch {
            val user = getCurrentUser() ?: return@launch
            isRefreshing.value = true
            runCatching {
                refreshFavoritePages(user.id)
            }.also {
                isRefreshing.value = false
            }
        }
    }

    /**
     * Costruisce il flusso completo di stato per la schermata.
     *
     * Il flusso parte sempre da uno stato loading, risolve l'utente corrente e poi combina
     * preferiti locali e stato sync. Se l'utente manca, emette uno stato vuoto invece di
     * forzare la UI a conoscere il dettaglio dell'autenticazione.
     *
     * @return stream di `FavoritesUiState` pronto per essere convertito in `LiveData`
     * @sideEffects nessuno diretto; osserva repository/use case che possono aggiornarsi nel tempo
     * @threadSafety pensato per essere raccolto dal lifecycle della UI
     */
    private fun observeFavoritePages(): Flow<FavoritesUiState> = flow {
        emit(FavoritesUiState(isLoading = true))
        val user = getCurrentUser()
        if (user == null) {
            emit(FavoritesUiState())
            return@flow
        }

        combine(
            getFavoritePages(user.id),
            observeSyncStatus(isRefreshing),
        ) { pages, syncStatus ->
            pages to syncStatus.toUiModel()
        }
            .catch { error ->
                emit(FavoritesUiState(errorMessage = error.message))
            }
            .collect { (pages, syncStatus) ->
                emit(
                    FavoritesUiState(
                        isLoading = false,
                        pages = pages.toUiModels(),
                        syncStatus = syncStatus,
                    ),
                )
            }
    }

    /**
     * Converte pagine di dominio in modelli Compose.
     *
     * I nomi autore vengono risolti una sola volta per lista corrente per evitare lookup
     * ripetuti durante il rendering delle card.
     *
     * @return lista di modelli UI senza dipendenze dal domain layer
     * @sideEffects può leggere i profili autore tramite use case
     * @threadSafety chiamata da coroutine del ViewModel
     */
    private suspend fun List<DiaryPage>.toUiModels(): List<FavoritePageUiModel> {
        val authorNames = map { page -> page.authorId }
            .distinct()
            .associateWith { authorId ->
                getUserProfileById(authorId)?.username ?: authorId
            }

        return map { page ->
            FavoritePageUiModel(
                pageId = page.id,
                diaryId = page.diaryId,
                dateText = DateUtils.formatTimestampForUi(page.createdAt),
                previewText = page.text,
                authorText = authorNames[page.authorId] ?: page.authorId,
                hasImage = !page.imageUri.isNullOrBlank(),
                hasAudio = !page.audioUri.isNullOrBlank(),
            )
        }
    }
}
