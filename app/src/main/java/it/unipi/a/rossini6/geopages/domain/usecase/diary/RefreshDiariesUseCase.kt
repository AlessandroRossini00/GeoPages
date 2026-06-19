package it.unipi.a.rossini6.geopages.domain.usecase.diary

import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository
/**
 * Use case che racchiude una regola applicativa riusabile dai ViewModel.
 * I ViewModel lo usano per non duplicare regole applicative nella UI.
 */
class RefreshDiariesUseCase(
    private val diaryRepository: DiaryRepository,
) {
    suspend operator fun invoke() {
        diaryRepository.refreshDiaries()
    }

    suspend fun nearby(
        latitude: Double,
        longitude: Double,
        radiusMeters: Double,
    ) {
        diaryRepository.refreshNearbyDiaries(
            latitude = latitude,
            longitude = longitude,
            radiusMeters = radiusMeters,
        )
    }
}
