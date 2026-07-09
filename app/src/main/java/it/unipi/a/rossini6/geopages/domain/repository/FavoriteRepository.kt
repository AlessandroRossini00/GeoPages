package it.unipi.a.rossini6.geopages.domain.repository

import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
import kotlinx.coroutines.flow.Flow

/**
 * Contratto di dominio per i preferiti dell'utente.
 *
 * Il preferito è una relazione utente-pagina, non una proprietà della pagina. Tenerlo in
 * un repository dedicato permette di sincronizzare creazioni e rimozioni offline senza
 * modificare il contenuto originale della pagina.
 *
 * @sideEffects dipendono dall'implementazione: scrittura locale, delete logica,
 * refresh remoto o richiesta di sincronizzazione
 * @threadSafety le implementazioni devono supportare chiamate da coroutine diverse
 */
interface FavoriteRepository {
    /**
     * Inverte lo stato preferito di una pagina per un utente.
     *
     * L'implementazione deve gestire sia il caso di nuova relazione sia quello di relazione
     * già esistente da riattivare o marcare per rimozione offline.
     *
     * @param userId identificativo dell'utente proprietario del preferito
     * @param pageId identificativo della pagina interessata
     * @return `true` se la pagina risulta preferita dopo l'operazione, `false` se risulta rimossa
     * @throws Throwable se lettura/scrittura locale o sync immediata falliscono
     * @sideEffects aggiorna la relazione preferito e può richiedere una sincronizzazione remota
     * @threadSafety demandata all'implementazione concreta
     */
    suspend fun toggleFavorite(userId: String, pageId: String): Boolean

    /**
     * Osserva le pagine salvate tra i preferiti da un utente.
     *
     * Il repository restituisce pagine di dominio perché la schermata preferiti mostra il
     * contenuto salvato, non i record tecnici della relazione.
     *
     * @param userId identificativo dell'utente
     * @return stream delle pagine preferite dall'utente
     * @sideEffects nessuno finché il Flow non viene raccolto
     * @threadSafety sicuro per più collector se l'implementazione sottostante lo supporta
     */
    fun getFavoritePages(userId: String): Flow<List<DiaryPage>>

    /**
     * Aggiorna la cache locale dei preferiti dell'utente dalla sorgente remota.
     *
     * Il refresh deve preservare operazioni locali pending, in particolare rimozioni
     * effettuate offline non ancora confermate dal remoto.
     *
     * @param userId identificativo dell'utente
     * @throws Throwable se fetch remoto, mapping o aggiornamento cache falliscono
     * @sideEffects può aggiornare la cache locale dei preferiti sincronizzati
     * @threadSafety demandata all'implementazione concreta
     */
    suspend fun refreshFavoritePages(userId: String)
}
