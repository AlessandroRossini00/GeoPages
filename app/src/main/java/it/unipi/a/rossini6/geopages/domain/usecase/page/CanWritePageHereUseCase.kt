package it.unipi.a.rossini6.geopages.domain.usecase.page

import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository

import it.unipi.a.rossini6.geopages.core.constants.AppConstants
import it.unipi.a.rossini6.geopages.core.location.DistanceCalculator
/**
 * Use case che racchiude una regola applicativa riusabile dai ViewModel.
 * I ViewModel lo usano per non duplicare regole applicative nella UI.
 */
class CanWritePageHereUseCase(
    private val diaryRepository: DiaryRepository,
) {
    suspend operator fun invoke(
        diaryId: String,
        userLatitude: Double,
        userLongitude: Double,
    ): Boolean {
        val diary = diaryRepository.getDiaryById(diaryId) ?: return false
        val distanceMeters = DistanceCalculator.distanceMeters(
            startLatitude = userLatitude,
            startLongitude = userLongitude,
            endLatitude = diary.latitude,
            endLongitude = diary.longitude,
        )
        return distanceMeters <= AppConstants.PAGE_WRITE_RADIUS_METERS
    }
}
