package it.unipi.a.rossini6.geopages.domain.usecase.diary

import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository

import it.unipi.a.rossini6.geopages.domain.model.Diary
/**
 * Use case che racchiude una regola applicativa riusabile dai ViewModel.
 * I ViewModel lo usano per non duplicare regole applicative nella UI.
 */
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
