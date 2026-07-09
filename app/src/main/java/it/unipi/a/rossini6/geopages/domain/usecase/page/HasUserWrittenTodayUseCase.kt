package it.unipi.a.rossini6.geopages.domain.usecase.page

import it.unipi.a.rossini6.geopages.core.utils.DateUtils
import it.unipi.a.rossini6.geopages.domain.repository.DiaryPageRepository

/**
 * Verifica se un autore ha già scritto oggi nel diario indicato.
 *
 * Questa regola impedisce a un singolo utente di occupare più volte la timeline dello
 * stesso diario nello stesso giorno, mantenendo il diario più collaborativo e meno
 * rumoroso.
 *
 * @param diaryPageRepository repository usato per interrogare le pagine già presenti
 * @sideEffects legge lo stato corrente delle pagine; non modifica dati
 * @threadSafety stateless; sicuro da condividere tra ViewModel/coroutine
 */
class HasUserWrittenTodayUseCase(
    private val diaryPageRepository: DiaryPageRepository,
) {
    /**
     * Controlla l'esistenza di una pagina dell'autore nella data odierna.
     *
     * @param diaryId identificativo del diario
     * @param authorId identificativo dell'autore
     * @return `true` se l'autore ha già scritto oggi in quel diario
     * @throws Throwable se il repository non riesce a completare la lettura
     * @sideEffects legge le pagine dal repository
     * @threadSafety stateless; la coerenza con scritture concorrenti dipende dal repository/storage
     */
    suspend operator fun invoke(diaryId: String, authorId: String): Boolean =
        diaryPageRepository.hasUserWrittenOnDate(
            diaryId = diaryId,
            authorId = authorId,
            pageDate = DateUtils.todayDateString(),
        )
}
