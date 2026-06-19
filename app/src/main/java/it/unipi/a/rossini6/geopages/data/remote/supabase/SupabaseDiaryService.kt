package it.unipi.a.rossini6.geopages.data.remote.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import it.unipi.a.rossini6.geopages.data.remote.dto.DiaryDto
/**
 * Supabase Diary Service isola le chiamate Supabase dietro un servizio dedicato.
 */
class SupabaseDiaryService(
    private val client: SupabaseClient,
) {
    suspend fun getDiaries(): List<DiaryDto> =
        client.from(TABLE_DIARIES)
            .select()
            .decodeList<DiaryDto>()

    suspend fun getDiariesInBounds(
        minLatitude: Double,
        maxLatitude: Double,
        minLongitude: Double,
        maxLongitude: Double,
    ): List<DiaryDto> =
        client.from(TABLE_DIARIES)
            .select {
                filter {
                    gte("latitude", minLatitude)
                    lte("latitude", maxLatitude)
                    gte("longitude", minLongitude)
                    lte("longitude", maxLongitude)
                }
            }
            .decodeList<DiaryDto>()

    suspend fun getDiaryById(id: String): DiaryDto? =
        client.from(TABLE_DIARIES)
            .select {
                filter {
                    eq("id", id)
                }
            }
            .decodeSingleOrNull<DiaryDto>()

    suspend fun upsertDiary(diary: DiaryDto) {
        require(diary.coverImageUri.startsWith("http://") || diary.coverImageUri.startsWith("https://")) {
            "La cover remota del diario deve essere un URL Supabase Storage."
        }
        client.from(TABLE_DIARIES).upsert(diary)
    }

    private companion object {
        const val TABLE_DIARIES = "diaries"
    }
}
