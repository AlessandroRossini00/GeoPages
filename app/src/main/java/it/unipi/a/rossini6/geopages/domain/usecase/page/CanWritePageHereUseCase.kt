package it.unipi.a.rossini6.geopages.domain.usecase.page

import it.unipi.a.rossini6.geopages.data.repository.LocalDiaryRepository

import it.unipi.a.rossini6.geopages.core.constants.AppConstants
import it.unipi.a.rossini6.geopages.core.location.DistanceCalculator

class CanWritePageHereUseCase(
    private val diaryRepository: LocalDiaryRepository,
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
