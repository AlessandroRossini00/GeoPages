package it.unipi.a.rossini6.geopages.domain.usecase.page

import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
import it.unipi.a.rossini6.geopages.domain.repository.DiaryPageRepository

/**
 * Recupera una pagina di diario tramite identificativo.
 *
 * Il use case mantiene la schermata di dettaglio separata dal repository concreto e
 * centralizza il contratto di lettura della singola pagina.
 *
 * @param diaryPageRepository repository delle pagine diario
 * @sideEffects nessuno direttamente; il repository può leggere o aggiornare cache locali
 * @threadSafety stateless; sicuro da condividere tra ViewModel/coroutine
 */
class GetDiaryPageByIdUseCase(
    private val diaryPageRepository: DiaryPageRepository,
) {
    /**
     * Cerca la pagina associata all'id indicato.
     *
     * @param pageId identificativo stabile della pagina
     * @return pagina trovata, oppure `null` se non esiste nella sorgente disponibile
     * @throws Throwable se il repository non riesce a completare la lettura
     * @sideEffects può leggere o aggiornare cache tramite il repository
     * @threadSafety stateless; sicuro da richiamare da coroutine diverse
     */
    suspend operator fun invoke(pageId: String): DiaryPage? =
        diaryPageRepository.getPageById(pageId)
}
