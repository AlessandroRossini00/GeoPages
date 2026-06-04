package it.unipi.a.rossini6.geopages.data.remote.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import it.unipi.a.rossini6.geopages.data.remote.dto.DiaryPageDto

class SupabasePageService(
    private val client: SupabaseClient,
) {
    suspend fun getPages(): List<DiaryPageDto> =
        client.from(TABLE_DIARY_PAGES)
            .select()
            .decodeList<DiaryPageDto>()

    suspend fun getPagesByDiaryId(diaryId: String): List<DiaryPageDto> =
        getPages().filter { page -> page.diaryId == diaryId }

    suspend fun getPageById(id: String): DiaryPageDto? =
        getPages().firstOrNull { page -> page.id == id }

    suspend fun upsertPage(page: DiaryPageDto) {
        client.from(TABLE_DIARY_PAGES).upsert(page)
    }

    private companion object {
        const val TABLE_DIARY_PAGES = "diary_pages"
    }
}
