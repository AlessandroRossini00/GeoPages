package it.unipi.a.rossini6.geopages.domain.usecase.diary

import it.unipi.a.rossini6.geopages.domain.model.Diary
import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository

/**
 * Recupera un diario tramite identificativo.
 *
 * Il use case mantiene i ViewModel separati dal repository concreto e centralizza il
 * punto in cui il dominio chiede un diario specifico.
 *
 * @param diaryRepository repository dei diari
 * @sideEffects nessuno direttamente; il repository può leggere o aggiornare cache locali
 * @threadSafety stateless; sicuro da condividere tra ViewModel/coroutine
 */
class GetDiaryByIdUseCase(
    private val diaryRepository: DiaryRepository,
) {
    /**
     * Cerca il diario associato all'id indicato.
     *
     * @param diaryId identificativo stabile del diario
     * @return diario trovato, oppure `null` se non esiste nella sorgente disponibile
     * @throws Throwable se il repository non riesce a completare la lettura
     * @sideEffects può leggere o aggiornare cache tramite il repository
     * @threadSafety stateless; sicuro da richiamare da coroutine diverse
     */
    suspend operator fun invoke(diaryId: String): Diary? =
        diaryRepository.getDiaryById(diaryId)
}
