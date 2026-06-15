package it.unipi.a.rossini6.geopages.domain.usecase.diary

import it.unipi.a.rossini6.geopages.domain.model.Diary
import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CanCreateDiaryHereUseCaseTest {
    @Test
    fun invoke_withoutNearbyDiaries_returnsTrue() = runBlocking {
        val useCase = CanCreateDiaryHereUseCase(
            FakeDiaryRepository(
                diaries = listOf(
                    diary(latitude = 43.7200, longitude = 10.4017),
                ),
            ),
        )

        assertTrue(useCase(latitude = 43.7160, longitude = 10.4017))
    }

    @Test
    fun invoke_withDiaryInsideCreationRadius_returnsFalse() = runBlocking {
        val useCase = CanCreateDiaryHereUseCase(
            FakeDiaryRepository(
                diaries = listOf(
                    diary(latitude = 43.7163, longitude = 10.4017),
                ),
            ),
        )

        assertFalse(useCase(latitude = 43.7160, longitude = 10.4017))
    }

    private fun diary(latitude: Double, longitude: Double): Diary =
        Diary(
            id = "diary-$latitude-$longitude",
            createdBy = "user",
            coverImageUri = "cover",
            latitude = latitude,
            longitude = longitude,
            address = null,
            createdAt = 0L,
        )

    private class FakeDiaryRepository(
        private val diaries: List<Diary>,
    ) : DiaryRepository {
        override fun getDiaries(): Flow<List<Diary>> = flowOf(diaries)
        override fun observePendingSyncCount(): Flow<Int> = flowOf(0)
        override suspend fun refreshDiaries() = Unit
        override suspend fun refreshNearbyDiaries(latitude: Double, longitude: Double, radiusMeters: Double) = Unit
        override suspend fun getDiaryById(id: String): Diary? = diaries.firstOrNull { it.id == id }
        override suspend fun createDiary(diary: Diary) = Unit
    }
}
