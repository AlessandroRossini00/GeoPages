package it.unipi.a.rossini6.geopages.domain.usecase.diary

import it.unipi.a.rossini6.geopages.domain.model.Diary
import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository

/**
 * Coordina la creazione di un diario.
 *
 * Il use case applica le regole minime del dominio prima di persistere: la cover è
 * obbligatoria e la posizione non deve sovrapporsi a un diario già esistente. Il
 * repository resta responsabile di salvataggio locale e sincronizzazione.
 *
 * @param diaryRepository repository usato per salvare il diario validato
 * @param canCreateDiaryHereUseCase regola geografica che impedisce duplicati troppo vicini
 * @sideEffects nessuno se le regole falliscono; altrimenti delega al repository la scrittura del diario
 * @threadSafety stateless; la protezione da creazioni concorrenti dipende dal repository/storage
 */
class CreateDiaryUseCase(
    private val diaryRepository: DiaryRepository,
    private val canCreateDiaryHereUseCase: CanCreateDiaryHereUseCase,
) {
    /**
     * Crea il diario se soddisfa le regole applicative.
     *
     * @param diary diario di dominio già costruito dal chiamante
     * @return `true` se il diario è stato accettato e inviato al repository, `false` se manca la cover o la zona è occupata
     * @throws Throwable se il controllo geografico o il salvataggio falliscono
     * @sideEffects può scrivere il diario localmente e richiedere una sincronizzazione remota
     * @threadSafety stateless; la gestione di duplicati concorrenti dipende dal repository/storage
     */
    suspend operator fun invoke(diary: Diary): Boolean {
        if (diary.coverImageUri.isBlank()) return false
        if (!canCreateDiaryHereUseCase(diary.latitude, diary.longitude)) return false

        diaryRepository.createDiary(diary)
        return true
    }
}
