package it.unipi.a.rossini6.geopages.data.remote.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import it.unipi.a.rossini6.geopages.data.remote.dto.DiaryDto

class SupabaseDiaryService(
    private val client: SupabaseClient,
) {
    suspend fun getDiaries(): List<DiaryDto> =
        client.from(TABLE_DIARIES)
            .select()
            .decodeList<DiaryDto>()

    suspend fun getDiaryById(id: String): DiaryDto? =
        getDiaries().firstOrNull { diary -> diary.id == id }

    suspend fun upsertDiary(diary: DiaryDto) {
        client.from(TABLE_DIARIES).upsert(diary)
    }

    private companion object {
        const val TABLE_DIARIES = "diaries"
    }
}
