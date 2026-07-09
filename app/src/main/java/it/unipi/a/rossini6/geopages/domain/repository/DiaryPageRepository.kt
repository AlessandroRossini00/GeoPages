package it.unipi.a.rossini6.geopages.domain.repository

import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
import kotlinx.coroutines.flow.Flow

/**
 * Contratto di dominio per le pagine dei diari.
 *
 * Le pagine formano la timeline del diario. Il repository espone lettura, refresh e
 * scrittura senza decidere le regole applicative: distanza dal luogo e limite giornaliero
 * restano responsabilità dei use case.
 *
 * @sideEffects dipendono dall'implementazione: osservazione locale, refresh remoto,
 * salvataggio media o richiesta di sincronizzazione
 * @threadSafety le implementazioni devono supportare chiamate da coroutine diverse
 */
interface DiaryPageRepository {
    /**
     * Osserva le pagine associate a un diario.
     *
     * Il Flow dovrebbe riflettere la cache locale anche quando esiste una sorgente remota,
     * così la timeline resta disponibile offline.
     *
     * @param diaryId identificativo del diario
     * @return stream delle pagine del diario
     * @sideEffects nessuno finché il Flow non viene raccolto
     * @threadSafety sicuro per più collector se l'implementazione sottostante lo supporta
     */
    fun getDiaryPages(diaryId: String): Flow<List<DiaryPage>>

    /**
     * Aggiorna la cache locale delle pagine di un diario dalla sorgente remota.
     *
     * Nelle implementazioni offline-first il refresh deve preservare pagine locali pending
     * e rimuovere solo record sincronizzati che non esistono più da remoto.
     *
     * @param diaryId identificativo del diario da aggiornare
     * @throws Throwable se fetch remoto, mapping o aggiornamento cache falliscono
     * @sideEffects può aggiornare la cache locale delle pagine sincronizzate
     * @threadSafety demandata all'implementazione concreta
     */
    suspend fun refreshDiaryPages(diaryId: String)

    /**
     * Recupera una pagina tramite identificativo stabile.
     *
     * Usato da dettaglio pagina e use case che devono operare su un singolo contributo.
     *
     * @param id identificativo della pagina
     * @return pagina trovata, oppure `null` se non esiste nella sorgente disponibile
     * @throws Throwable se lettura locale o recupero remoto falliscono
     * @sideEffects può aggiornare cache locali nelle implementazioni offline-first
     * @threadSafety demandata all'implementazione concreta
     */
    suspend fun getPageById(id: String): DiaryPage?

    /**
     * Aggiunge una nuova pagina al diario.
     *
     * La pagina deve essere già stata validata dai use case. Il repository si occupa di
     * persistere testo e media e, se necessario, marcarla come pending upload.
     *
     * @param page pagina di dominio da persistere
     * @throws Throwable se salvataggio locale, media o sync immediata falliscono
     * @sideEffects scrive la pagina e può richiedere una sincronizzazione remota
     * @threadSafety demandata all'implementazione concreta
     */
    suspend fun addPage(page: DiaryPage)

    /**
     * Verifica se un autore ha già scritto una pagina in un diario in una data specifica.
     *
     * Il repository fornisce il dato necessario alla regola, ma la decisione finale
     * sull'autorizzazione alla scrittura resta nel use case.
     *
     * @param diaryId identificativo del diario
     * @param authorId identificativo dell'autore
     * @param pageDate giorno logico della pagina nel formato usato dal dominio
     * @return `true` se esiste già una pagina dell'autore per quel diario e quel giorno
     * @throws Throwable se la lettura della sorgente disponibile fallisce
     * @sideEffects nessuno nelle implementazioni locali; eventuale fetch remoto dipende dall'implementazione
     * @threadSafety demandata all'implementazione concreta
     */
    suspend fun hasUserWrittenOnDate(
        diaryId: String,
        authorId: String,
        pageDate: String,
    ): Boolean
}
