package it.unipi.a.rossini6.geopages.domain.usecase.page

import it.unipi.a.rossini6.geopages.core.utils.DateUtils
import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
import it.unipi.a.rossini6.geopages.domain.repository.DiaryPageRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HasUserWrittenTodayUseCaseTest {
    @Test
    fun invoke_withoutPageToday_returnsFalse() = runBlocking {
        val useCase = HasUserWrittenTodayUseCase(FakeDiaryPageRepository(hasWritten = false))

        assertFalse(useCase(diaryId = "diary", authorId = "user"))
    }

    @Test
    fun invoke_withPageToday_returnsTrue() = runBlocking {
        val useCase = HasUserWrittenTodayUseCase(FakeDiaryPageRepository(hasWritten = true))

        assertTrue(useCase(diaryId = "diary", authorId = "user"))
    }

    private class FakeDiaryPageRepository(
        private val hasWritten: Boolean,
    ) : DiaryPageRepository {
        override fun getDiaryPages(diaryId: String): Flow<List<DiaryPage>> = flowOf(emptyList())
        override suspend fun refreshDiaryPages(diaryId: String) = Unit
        override suspend fun getPageById(id: String): DiaryPage? = null
        override suspend fun addPage(page: DiaryPage) = Unit

        override suspend fun hasUserWrittenOnDate(
            diaryId: String,
            authorId: String,
            pageDate: String,
        ): Boolean =
            hasWritten &&
                diaryId == "diary" &&
                authorId == "user" &&
                pageDate == DateUtils.todayDateString()
    }
}
