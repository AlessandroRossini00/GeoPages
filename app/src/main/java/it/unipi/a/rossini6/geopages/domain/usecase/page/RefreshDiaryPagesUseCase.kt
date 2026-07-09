package it.unipi.a.rossini6.geopages.domain.usecase.page

import it.unipi.a.rossini6.geopages.domain.repository.DiaryPageRepository

/**
 * Richiede l'aggiornamento della timeline di un diario.
 *
 * Il use case tiene il refresh fuori dai ViewModel: la UI chiede l'aggiornamento, mentre
 * il repository decide se recuperare dal remoto, preservare pagine pending o fare una no-op locale.
 *
 * @param diaryPageRepository repository responsabile di refresh e cache locale delle pagine
 * @sideEffects nessuno direttamente; delega al repository l'aggiornamento della cache
 * @threadSafety stateless; sicuro da condividere tra ViewModel/coroutine
 */
class RefreshDiaryPagesUseCase(
    private val diaryPageRepository: DiaryPageRepository,
) {
    /**
     * Aggiorna le pagine del diario indicato.
     *
     * @param diaryId identificativo del diario da aggiornare
     * @throws Throwable se il repository fallisce durante fetch remoto, mapping o aggiornamento cache
     * @sideEffects può aggiornare la cache locale delle pagine sincronizzate
     * @threadSafety stateless; la concorrenza del refresh dipende dal repository sottostante
     */
    suspend operator fun invoke(diaryId: String) {
        diaryPageRepository.refreshDiaryPages(diaryId)
    }
}
