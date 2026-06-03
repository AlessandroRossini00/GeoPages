package it.unipi.a.rossini6.geopages.domain.usecase.diary

import it.unipi.a.rossini6.geopages.data.repository.LocalDiaryRepository

import it.unipi.a.rossini6.geopages.core.constants.AppConstants
import it.unipi.a.rossini6.geopages.core.location.DistanceCalculator
import kotlinx.coroutines.flow.first

class CanCreateDiaryHereUseCase(
    private val diaryRepository: LocalDiaryRepository,
) {
    suspend operator fun invoke(latitude: Double, longitude: Double): Boolean {
        val diaries = diaryRepository.getDiaries().first()
        return diaries.none { diary ->
            DistanceCalculator.distanceMeters(
                startLatitude = latitude,
                startLongitude = longitude,
                endLatitude = diary.latitude,
                endLongitude = diary.longitude,
            ) < AppConstants.DIARY_CREATION_RADIUS_METERS
        }
    }
}
