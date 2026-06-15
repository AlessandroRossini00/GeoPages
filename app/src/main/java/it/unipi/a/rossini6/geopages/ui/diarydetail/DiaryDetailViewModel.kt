package it.unipi.a.rossini6.geopages.ui.diarydetail

import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import it.unipi.a.rossini6.geopages.core.location.DistanceCalculator
import it.unipi.a.rossini6.geopages.core.location.UserLocation
import it.unipi.a.rossini6.geopages.core.utils.DateUtils
import it.unipi.a.rossini6.geopages.domain.model.Diary
import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
import it.unipi.a.rossini6.geopages.domain.model.UserProfile
import it.unipi.a.rossini6.geopages.domain.usecase.auth.GetCurrentUserUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.GetUserProfileByIdUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.comment.GetPageCommentsUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.comment.RefreshPageCommentsUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.diary.GetDiaryByIdUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.favorite.GetFavoritePagesUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.favorite.RefreshFavoritePagesUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.page.GetDiaryPagesUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.page.RefreshDiaryPagesUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.sync.ObserveSyncStatusUseCase
import it.unipi.a.rossini6.geopages.ui.common.toUiModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class DiaryDetailViewModel(
    private val diaryId: String?,
    private val getCurrentUser: GetCurrentUserUseCase,
    private val getUserProfileById: GetUserProfileByIdUseCase,
    private val getDiaryById: GetDiaryByIdUseCase,
    private val getDiaryPages: GetDiaryPagesUseCase,
    private val refreshDiaryPages: RefreshDiaryPagesUseCase,
    private val getPageComments: GetPageCommentsUseCase,
    private val refreshPageComments: RefreshPageCommentsUseCase,
    private val getFavoritePages: GetFavoritePagesUseCase,
    private val refreshFavoritePages: RefreshFavoritePagesUseCase,
    private val observeSyncStatus: ObserveSyncStatusUseCase,
) : ViewModel() {
    private val userLocation = MutableStateFlow<UserLocation?>(null)
    private val diary = MutableStateFlow<Diary?>(null)
    private val currentUserId = MutableStateFlow<String?>(null)
    private val isInitialLoading = MutableStateFlow(true)
    private val isRefreshingRemote = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val userDisplayNames = MutableStateFlow<Map<String, String>>(emptyMap())

    private val favoritePageIds: Flow<Set<String>> = currentUserId
        .flatMapLatest { userId ->
            if (userId == null) {
                flowOf(emptySet())
            } else {
                getFavoritePages(userId).map { pages -> pages.map { it.id }.toSet() }
            }
        }
    private val syncAndError = combine(
        observeSyncStatus(isRefreshingRemote),
        errorMessage,
    ) { syncStatus, error ->
        syncStatus.toUiModel() to error
    }

    val uiState: LiveData<DiaryDetailUiState> = diary
        .flatMapLatest { loadedDiary ->
            if (loadedDiary == null) {
                combine(
                    isInitialLoading,
                    errorMessage,
                    observeSyncStatus(isRefreshingRemote),
                ) { isLoading, error, syncStatus ->
                    DiaryDetailUiState(
                        isLoading = isLoading,
                        syncStatus = syncStatus.toUiModel(),
                        errorMessage = if (isLoading) error else error ?: "Diario non trovato.",
                    )
                }
            } else {
                getDiaryPages(loadedDiary.id)
                    .flatMapLatest { pages ->
                        combinePageDetails(
                            diary = loadedDiary,
                            pages = pages,
                            favoritePageIdsFlow = favoritePageIds,
                        )
                    }
            }
        }
        .catch { error ->
            emit(DiaryDetailUiState(errorMessage = error.message ?: "Errore durante il caricamento."))
        }
        .asLiveData()

    init {
        loadLocalData()
    }

    private fun loadLocalData() {
        viewModelScope.launch {
            if (diaryId.isNullOrBlank()) {
                errorMessage.value = "Diario non trovato."
                isInitialLoading.value = false
                return@launch
            }

            val loadedDiary = getDiaryById(diaryId)
            if (loadedDiary == null) {
                errorMessage.value = "Diario non trovato."
                isInitialLoading.value = false
                return@launch
            }

            currentUserId.value = getCurrentUser()?.id
            refreshUserDisplayNames(loadedDiary, getDiaryPages(loadedDiary.id).first())
            diary.value = loadedDiary
            isInitialLoading.value = false
            refreshRemoteData(loadedDiary.id, currentUserId.value)
        }
    }

    private fun refreshRemoteData(diaryId: String, userId: String?) {
        viewModelScope.launch {
            errorMessage.value = null
            isRefreshingRemote.value = true
            runCatching {
                refreshDiaryPages(diaryId)
                getDiaryPages(diaryId)
                    .first()
                    .also { pages ->
                        diary.value?.let { currentDiary ->
                            refreshUserDisplayNames(currentDiary, pages)
                        }
                    }
                    .forEach { page ->
                        refreshPageComments(page.id)
                    }
                if (userId != null) {
                    refreshFavoritePages(userId)
                }
            }.onSuccess {
                errorMessage.value = null
            }.onFailure {
                /*
                 * Il refresh remoto e' best-effort: se l'utente e' offline,
                 * il diario locale deve restare leggibile senza mostrare un
                 * errore bloccante dentro la lista delle pagine.
                 */
            }.also {
                isRefreshingRemote.value = false
            }
        }
    }

    fun setUserLocation(location: UserLocation) {
        userLocation.value = location
    }

    private fun combinePageDetails(
        diary: Diary,
        pages: List<DiaryPage>,
        favoritePageIdsFlow: Flow<Set<String>>,
    ): Flow<DiaryDetailUiState> {
        val commentCountsFlow = if (pages.isEmpty()) {
            flowOf(emptyMap())
        } else {
            combine(
                pages.map { page ->
                    getPageComments(page.id).map { comments -> page.id to comments.size }
                },
            ) { counts ->
                counts.toMap()
            }
        }

        return combine(
            commentCountsFlow,
            favoritePageIdsFlow,
            userLocation,
            userDisplayNames,
            syncAndError,
        ) { commentCounts, favoritePageIds, location, displayNames, syncAndError ->
            val (syncStatus, error) = syncAndError
            DiaryDetailUiState(
                diaryId = diary.id,
                coverImageUri = diary.coverImageUri,
                titleText = diary.address ?: "Diario del luogo",
                positionText = formatPosition(diary, location),
                createdByText = "Creato da ${displayNames[diary.createdBy] ?: diary.createdBy}",
                createdAtText = "Creato il ${DateUtils.formatTimestampForUi(diary.createdAt)}",
                pages = pages.map { page ->
                    page.toUiModel(
                        commentCount = commentCounts[page.id] ?: 0,
                        isFavorite = favoritePageIds.contains(page.id),
                        authorName = displayNames[page.authorId] ?: page.authorId,
                    )
                },
                syncStatus = syncStatus,
                errorMessage = error,
            )
        }
    }

    private fun DiaryPage.toUiModel(
        commentCount: Int,
        isFavorite: Boolean,
        authorName: String,
    ): DiaryPageUiModel =
        DiaryPageUiModel(
            pageId = id,
            dateText = DateUtils.formatTimestampForUi(createdAt),
            authorName = authorName,
            text = text,
            hasImage = imageUri != null,
            hasAudio = audioUri != null,
            commentCountText = when (commentCount) {
                0 -> "Nessun commento"
                1 -> "1 commento"
                else -> "$commentCount commenti"
            },
            isFavorite = isFavorite,
        )

    private suspend fun refreshUserDisplayNames(diary: Diary, pages: List<DiaryPage>) {
        val userIds = (pages.map { page -> page.authorId } + diary.createdBy)
            .filter { id -> id.isNotBlank() }
            .distinct()
        val displayNames = userIds.associate { userId ->
            userId to (getUserProfileById(userId)?.displayName() ?: userId)
        }
        userDisplayNames.value = displayNames
    }

    private fun UserProfile.displayName(): String =
        username.ifBlank { fullName.orEmpty() }.ifBlank { id }

    private fun formatPosition(diary: Diary, location: UserLocation?): String {
        val coordinates = "%.5f, %.5f".format(diary.latitude, diary.longitude)
        if (location == null) return coordinates

        val distanceMeters = DistanceCalculator.distanceMeters(
            startLatitude = location.latitude,
            startLongitude = location.longitude,
            endLatitude = diary.latitude,
            endLongitude = diary.longitude,
        )
        val distanceText = if (distanceMeters < 1000) {
            "${distanceMeters.toInt()} m da te"
        } else {
            "%.1f km da te".format(distanceMeters / 1000)
        }
        val accuracyText = location.accuracyMeters?.let { "accuratezza circa ${it.toInt()} m" }
            ?: "accuratezza n.d."
        return "$coordinates\n$distanceText ($accuracyText)"
    }
}
