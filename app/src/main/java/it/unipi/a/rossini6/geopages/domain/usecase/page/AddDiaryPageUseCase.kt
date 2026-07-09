package it.unipi.a.rossini6.geopages.domain.usecase.page

import it.unipi.a.rossini6.geopages.core.utils.DateUtils
import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
import it.unipi.a.rossini6.geopages.domain.repository.DiaryPageRepository

/**
 * Coordina l'aggiunta di una pagina alla timeline di un diario.
 *
 * Il use case concentra le regole principali di scrittura: testo obbligatorio, pagina
 * datata oggi, utente fisicamente vicino al luogo del diario e massimo una pagina al
 * giorno per autore. Il repository resta responsabile di persistenza e sincronizzazione.
 *
 * @param diaryPageRepository repository usato per salvare la pagina validata
 * @param canWritePageHereUseCase regola geografica che verifica la vicinanza al diario
 * @param hasUserWrittenTodayUseCase regola temporale che impedisce duplicati giornalieri
 * @sideEffects nessuno se una regola fallisce; altrimenti delega al repository la scrittura della pagina
 * @threadSafety stateless; la protezione da scritture concorrenti dipende dal repository/storage
 */
class AddDiaryPageUseCase(
    private val diaryPageRepository: DiaryPageRepository,
    private val canWritePageHereUseCase: CanWritePageHereUseCase,
    private val hasUserWrittenTodayUseCase: HasUserWrittenTodayUseCase,
) {
    /**
     * Aggiunge la pagina se tutte le regole applicative sono soddisfatte.
     *
     * @param page pagina di dominio già costruita dal chiamante
     * @param userLatitude latitudine corrente dell'utente
     * @param userLongitude longitudine corrente dell'utente
     * @return `true` se la pagina è stata accettata e inviata al repository, `false` se una regola fallisce
     * @throws Throwable se i controlli o il salvataggio falliscono per errori repository/storage
     * @sideEffects può scrivere la pagina localmente e richiedere una sincronizzazione remota
     * @threadSafety stateless; la gestione di duplicati concorrenti dipende dal repository/storage
     */
    suspend operator fun invoke(
        page: DiaryPage,
        userLatitude: Double,
        userLongitude: Double,
    ): Boolean {
        if (page.text.isBlank()) return false
        if (page.pageDate != DateUtils.todayDateString()) return false
        if (!canWritePageHereUseCase(page.diaryId, userLatitude, userLongitude)) return false
        if (hasUserWrittenTodayUseCase(page.diaryId, page.authorId)) return false

        diaryPageRepository.addPage(page)
        return true
    }
}
