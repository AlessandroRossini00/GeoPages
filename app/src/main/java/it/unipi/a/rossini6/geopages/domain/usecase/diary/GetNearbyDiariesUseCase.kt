package it.unipi.a.rossini6.geopages.domain.usecase.diary

import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository

import it.unipi.a.rossini6.geopages.core.constants.AppConstants
import it.unipi.a.rossini6.geopages.core.location.DistanceCalculator
import it.unipi.a.rossini6.geopages.domain.model.Diary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
/**
 * Use case che racchiude una regola applicativa riusabile dai ViewModel.
 * I ViewModel lo usano per non duplicare regole applicative nella UI.
 */
class GetNearbyDiariesUseCase(
    private val diaryRepository: DiaryRepository,
) {
    operator fun invoke(
        latitude: Double,
        longitude: Double,
        radiusMeters: Double = AppConstants.DIARY_SEARCH_RADIUS_METERS,
    ): Flow<List<Diary>> =
        diaryRepository.getDiaries().map { diaries ->
            diaries.filter { diary ->
                DistanceCalculator.distanceMeters(
                    startLatitude = latitude,
                    startLongitude = longitude,
                    endLatitude = diary.latitude,
                    endLongitude = diary.longitude,
                ) <= radiusMeters
            }
        }
}
