package it.unipi.a.rossini6.geopages.domain.usecase.diary

import it.unipi.a.rossini6.geopages.domain.model.Diary
import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository

class CreateDiaryUseCase(
    private val diaryRepository: DiaryRepository,
    private val canCreateDiaryHereUseCase: CanCreateDiaryHereUseCase,
) {
    suspend operator fun invoke(diary: Diary): Boolean {
        if (diary.coverImageUri.isBlank()) return false
        if (!canCreateDiaryHereUseCase(diary.latitude, diary.longitude)) return false

        diaryRepository.createDiary(diary)
        return true
    }
}
