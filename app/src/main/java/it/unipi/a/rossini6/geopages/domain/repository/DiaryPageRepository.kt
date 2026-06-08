package it.unipi.a.rossini6.geopages.domain.repository

import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
import kotlinx.coroutines.flow.Flow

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
