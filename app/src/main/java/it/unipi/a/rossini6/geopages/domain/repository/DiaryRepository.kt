package it.unipi.a.rossini6.geopages.domain.repository

import it.unipi.a.rossini6.geopages.domain.model.Diary
import kotlinx.coroutines.flow.Flow
/**
 * Repository che definisce il contratto che il dominio usa senza conoscere l implementazione concreta.
 * Tiene il resto dell app separato dai dettagli di persistenza e rete.
 */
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
