package it.unipi.a.rossini6.geopages.domain.usecase.page

import it.unipi.a.rossini6.geopages.domain.model.Diary
import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CanWritePageHereUseCaseTest {
    @Test
    fun invoke_whenUserIsClose_returnsTrue() = runBlocking {
        val useCase = CanWritePageHereUseCase(
            FakeDiaryRepository(
                diary = diary(latitude = 43.7160, longitude = 10.4017),
            ),
        )

        assertTrue(
            useCase(
                diaryId = "diary",
                userLatitude = 43.7162,
                userLongitude = 10.4017,
            ),
        )
    }

    @Test
    fun invoke_whenUserIsFar_returnsFalse() = runBlocking {
        val useCase = CanWritePageHereUseCase(
            FakeDiaryRepository(
                diary = diary(latitude = 43.7160, longitude = 10.4017),
            ),
        )

        assertFalse(
            useCase(
                diaryId = "diary",
                userLatitude = 43.7170,
                userLongitude = 10.4017,
            ),
        )
    }

    private fun diary(latitude: Double, longitude: Double): Diary =
        Diary(
            id = "diary",
            createdBy = "user",
            coverImageUri = "cover",
            latitude = latitude,
            longitude = longitude,
            address = null,
            createdAt = 0L,
        )

    private class FakeDiaryRepository(
        private val diary: Diary,
    ) : DiaryRepository {
        override fun getDiaries(): Flow<List<Diary>> = flowOf(listOf(diary))
        override fun observePendingSyncCount(): Flow<Int> = flowOf(0)
        override suspend fun refreshDiaries() = Unit
        override suspend fun refreshNearbyDiaries(latitude: Double, longitude: Double, radiusMeters: Double) = Unit
        override suspend fun getDiaryById(id: String): Diary? = diary.takeIf { it.id == id }
        override suspend fun createDiary(diary: Diary) = Unit
    }
}
