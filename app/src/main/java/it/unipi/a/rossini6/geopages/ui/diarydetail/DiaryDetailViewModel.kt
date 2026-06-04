package it.unipi.a.rossini6.geopages.ui.diarydetail

import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.liveData
import it.unipi.a.rossini6.geopages.core.location.DistanceCalculator
import it.unipi.a.rossini6.geopages.core.location.UserLocation
import it.unipi.a.rossini6.geopages.core.utils.DateUtils
import it.unipi.a.rossini6.geopages.domain.model.Diary
import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
import it.unipi.a.rossini6.geopages.domain.usecase.auth.GetCurrentUserUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.comment.GetPageCommentsUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.diary.GetDiaryByIdUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.favorite.GetFavoritePagesUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.favorite.RefreshFavoritePagesUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.page.GetDiaryPagesUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.page.RefreshDiaryPagesUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class DiaryDetailViewModel(
    private val diaryId: String?,
    private val getCurrentUser: GetCurrentUserUseCase,
    private val getDiaryById: GetDiaryByIdUseCase,
    private val getDiaryPages: GetDiaryPagesUseCase,
    private val refreshDiaryPages: RefreshDiaryPagesUseCase,
    private val getPageComments: GetPageCommentsUseCase,
    private val getFavoritePages: GetFavoritePagesUseCase,
    private val refreshFavoritePages: RefreshFavoritePagesUseCase,
) : ViewModel() {
    private val userLocation = MutableStateFlow<UserLocation?>(null)

    val uiState: LiveData<DiaryDetailUiState> = liveData {
        emit(DiaryDetailUiState(isLoading = true))

        if (diaryId.isNullOrBlank()) {
            emit(DiaryDetailUiState(errorMessage = "Diario non trovato."))
            return@liveData
        }

        val diary = getDiaryById(diaryId)
        if (diary == null) {
            emit(DiaryDetailUiState(errorMessage = "Diario non trovato."))
            return@liveData
        }

        val user = getCurrentUser()
        refreshDiaryPages(diaryId)
        if (user != null) {
            refreshFavoritePages(user.id)
        }
        val favoritePagesFlow = user?.let { currentUser ->
            getFavoritePages(currentUser.id).map { pages -> pages.map { it.id }.toSet() }
        } ?: flowOf(emptySet())

        getDiaryPages(diaryId)
            .flatMapLatest { pages ->
                combinePageDetails(diary, pages, favoritePagesFlow)
            }
            .catch { error ->
                emit(
                    DiaryDetailUiState(
                        diaryId = diary.id,
                        coverImageUri = diary.coverImageUri,
                        titleText = diary.address ?: "Diario del luogo",
                        positionText = formatPosition(diary, userLocation.value),
                        createdByText = "Creato da ${diary.createdBy}",
                        createdAtText = "Creato il ${DateUtils.formatTimestampForUi(diary.createdAt)}",
                        errorMessage = error.message,
                    ),
                )
            }
            .collect { state ->
                emit(state)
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

        return combine(commentCountsFlow, favoritePageIdsFlow, userLocation) { commentCounts, favoritePageIds, location ->
            DiaryDetailUiState(
                diaryId = diary.id,
                coverImageUri = diary.coverImageUri,
                titleText = diary.address ?: "Diario del luogo",
                positionText = formatPosition(diary, location),
                createdByText = "Creato da ${diary.createdBy}",
                createdAtText = "Creato il ${DateUtils.formatTimestampForUi(diary.createdAt)}",
                pages = pages.map { page ->
                    page.toUiModel(
                        commentCount = commentCounts[page.id] ?: 0,
                        isFavorite = favoritePageIds.contains(page.id),
                    )
                },
            )
        }
    }

    private fun DiaryPage.toUiModel(commentCount: Int, isFavorite: Boolean): DiaryPageUiModel =
        DiaryPageUiModel(
            pageId = id,
            dateText = pageDate,
            authorText = "Autore: $authorId",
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
