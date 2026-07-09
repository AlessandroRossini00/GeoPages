package it.unipi.a.rossini6.geopages.domain.repository

import it.unipi.a.rossini6.geopages.domain.model.Comment
import kotlinx.coroutines.flow.Flow

/**
 * Contratto di dominio per i commenti delle pagine.
 *
 * I commenti sono contenuti secondari rispetto alla pagina, ma seguono lo stesso modello
 * offline-first: la UI osserva la cache locale e i repository concreti decidono quando
 * sincronizzare con la sorgente remota.
 *
 * @sideEffects dipendono dall'implementazione: osservazione locale, refresh remoto,
 * salvataggio locale o richiesta di sincronizzazione
 * @threadSafety le implementazioni devono supportare chiamate da coroutine diverse
 */
interface CommentRepository {
    /**
     * Osserva i commenti associati a una pagina.
     *
     * Il Flow permette alla UI di aggiornarsi quando arrivano nuovi commenti locali o
     * quando un refresh remoto aggiorna la cache.
     *
     * @param pageId identificativo della pagina
     * @return stream dei commenti della pagina
     * @sideEffects nessuno finché il Flow non viene raccolto
     * @threadSafety sicuro per più collector se l'implementazione sottostante lo supporta
     */
    fun getPageComments(pageId: String): Flow<List<Comment>>

    /**
     * Aggiorna la cache locale dei commenti di una pagina dalla sorgente remota.
     *
     * Il refresh deve evitare di cancellare commenti locali ancora pending, altrimenti
     * l'utente perderebbe contributi scritti offline.
     *
     * @param pageId identificativo della pagina
     * @throws Throwable se fetch remoto, mapping o aggiornamento cache falliscono
     * @sideEffects può aggiornare la cache locale dei commenti sincronizzati
     * @threadSafety demandata all'implementazione concreta
     */
    suspend fun refreshPageComments(pageId: String)

    /**
     * Aggiunge un commento a una pagina.
     *
     * La validazione del testo e dell'utente autore resta nei use case o nella UI; il
     * repository persiste il modello già accettato dal dominio.
     *
     * @param comment commento di dominio da persistere
     * @throws Throwable se salvataggio locale o sync immediata falliscono
     * @sideEffects scrive il commento e può richiedere una sincronizzazione remota
     * @threadSafety demandata all'implementazione concreta
     */
    suspend fun addComment(comment: Comment)
}
