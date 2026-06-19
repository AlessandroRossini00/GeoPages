package it.unipi.a.rossini6.geopages.domain.repository

import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
import kotlinx.coroutines.flow.Flow
/**
 * Repository che definisce il contratto che il dominio usa senza conoscere l implementazione concreta.
 * Tiene il resto dell app separato dai dettagli di persistenza e rete.
 */
interface DiaryPageRepository {
    fun getDiaryPages(diaryId: String): Flow<List<DiaryPage>>

    suspend fun refreshDiaryPages(diaryId: String)

    suspend fun getPageById(id: String): DiaryPage?

    suspend fun addPage(page: DiaryPage)

    suspend fun hasUserWrittenOnDate(
        diaryId: String,
        authorId: String,
        pageDate: String,
    ): Boolean
}
