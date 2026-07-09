package it.unipi.a.rossini6.geopages.domain.usecase.page

import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
import it.unipi.a.rossini6.geopages.domain.repository.DiaryPageRepository
import kotlinx.coroutines.flow.Flow

/**
 * Espone la timeline osservabile di un diario.
 *
 * Il use case restituisce direttamente il `Flow` del repository perché la UI deve
 * aggiornarsi quando vengono aggiunte pagine locali o quando un refresh remoto aggiorna
 * la cache.
 *
 * @param diaryPageRepository repository che fornisce la sorgente osservabile delle pagine
 * @sideEffects nessuno finché il Flow restituito non viene raccolto
 * @threadSafety stateless; sicuro da condividere tra ViewModel/coroutine
 */
class GetDiaryPagesUseCase(
    private val diaryPageRepository: DiaryPageRepository,
) {
    /**
     * Osserva le pagine associate al diario indicato.
     *
     * @param diaryId identificativo del diario
     * @return stream della timeline del diario
     * @sideEffects nessuno finché il Flow non viene raccolto
     * @threadSafety sicuro per più collector se il repository sottostante lo supporta
     */
    operator fun invoke(diaryId: String): Flow<List<DiaryPage>> =
        diaryPageRepository.getDiaryPages(diaryId)
}
