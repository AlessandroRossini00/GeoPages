package it.unipi.a.rossini6.geopages.domain.usecase.diary

import it.unipi.a.rossini6.geopages.data.repository.LocalDiaryRepository

import it.unipi.a.rossini6.geopages.domain.model.Diary

class CreateDiaryUseCase(
    private val diaryRepository: LocalDiaryRepository,
    private val canCreateDiaryHereUseCase: CanCreateDiaryHereUseCase,
) {
    suspend operator fun invoke(diary: Diary): Boolean {
        if (diary.coverImageUri.isBlank()) return false
        if (!canCreateDiaryHereUseCase(diary.latitude, diary.longitude)) return false

        diaryRepository.createDiary(diary)
        return true
    }
}
