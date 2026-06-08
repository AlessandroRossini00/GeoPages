package it.unipi.a.rossini6.geopages.domain.repository

import it.unipi.a.rossini6.geopages.domain.model.Diary
import kotlinx.coroutines.flow.Flow

interface DiaryRepository {
    fun getDiaries(): Flow<List<Diary>>

    fun observePendingSyncCount(): Flow<Int>

    suspend fun refreshDiaries()

    suspend fun refreshNearbyDiaries(
        latitude: Double,
        longitude: Double,
        radiusMeters: Double,
    )

    suspend fun getDiaryById(id: String): Diary?

    suspend fun createDiary(diary: Diary)
}
