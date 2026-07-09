package it.unipi.a.rossini6.geopages.data.remote.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import it.unipi.a.rossini6.geopages.data.remote.dto.CommentDto

/**
 * Servizio PostgREST per la tabella remota `comments`.
 *
 * Il servizio espone solo operazioni remote tipizzate e non mantiene cache o stato di
 * sincronizzazione. Visibilità, permessi di scrittura e ownership dei commenti restano
 * responsabilità delle policy Supabase/RLS e dei repository che coordinano Room e remoto.
 *
 * @param client client Supabase condiviso da usare per eseguire query PostgREST sulla
 * tabella remota dei commenti
 * @sideEffects nessuno a livello di istanza; le funzioni di scrittura modificano la tabella
 * remota `comments`
 * @threadSafety non mantiene stato mutabile interno; la concorrenza effettiva è gestita
 * dal client Supabase e dai vincoli della tabella remota
 */
class SupabaseCommentService(
    private val client: SupabaseClient,
) {
    /**
     * Recupera tutti i commenti visibili all'utente corrente secondo le policy remote.
     *
     * Questa lettura è volutamente generica e va usata solo per flussi che hanno davvero
     * bisogno dell'intera collezione. Per la schermata di dettaglio pagina è preferibile
     * `getCommentsByPageId()`, che limita traffico e deserializzazione al contesto utile.
     *
     * @return tutti i commenti remoti visibili all'utente corrente, rappresentati come DTO
     * da convertire poi in modelli locali/domain
     * @throws io.github.jan.supabase.exceptions.HttpRequestException se PostgREST rifiuta
     * la lettura, le policy RLS negano l'accesso o la richiesta non arriva al server
     * @throws io.github.jan.supabase.exceptions.SupabaseEncodingException se la risposta
     * remota non rispetta la forma attesa da `CommentDto`
     * @sideEffects nessuno
     * @threadSafety sicura per chiamate concorrenti; legge uno snapshot remoto e non modifica
     * stato locale del servizio
     */
    suspend fun getComments(): List<CommentDto> =
        client.from(TABLE_COMMENTS)
            .select()
            .decodeList<CommentDto>()

    /**
     * Recupera i commenti remoti associati a una pagina.
     *
     * Il filtro su `page_id` mantiene il refresh coerente con la granularità della UI e
     * con il repository offline-first, che sostituisce localmente solo i commenti della
     * pagina richiesta.
     *
     * @param pageId identificativo della pagina usato per limitare la lettura ai suoi commenti
     * remoti confermati
     * @return commenti remoti associati alla pagina indicata, rappresentati come DTO
     * @throws io.github.jan.supabase.exceptions.HttpRequestException se PostgREST rifiuta
     * la lettura, le policy RLS negano l'accesso o la richiesta non arriva al server
     * @throws io.github.jan.supabase.exceptions.SupabaseEncodingException se la risposta
     * remota non rispetta la forma attesa da `CommentDto`
     * @sideEffects nessuno
     * @threadSafety sicura per chiamate concorrenti; legge uno snapshot remoto e non modifica
     * stato locale del servizio
     */
    suspend fun getCommentsByPageId(pageId: String): List<CommentDto> =
        client.from(TABLE_COMMENTS)
            .select {
                filter {
                    eq("page_id", pageId)
                }
            }
            .decodeList<CommentDto>()

    /**
     * Inserisce o aggiorna un commento remoto.
     *
     * L'id viene generato localmente prima dell'upload: usare `upsert` rende il retry della
     * sincronizzazione idempotente e impedisce duplicati se una richiesta viene ripetuta
     * dopo un errore di rete.
     *
     * @param comment DTO completo del commento da inserire o aggiornare nella tabella
     * remota `comments`
     * @throws io.github.jan.supabase.exceptions.HttpRequestException se PostgREST rifiuta
     * la scrittura, le policy RLS negano l'operazione o la richiesta non arriva al server
     * @throws io.github.jan.supabase.exceptions.SupabaseEncodingException se `comment` non
     * può essere serializzato nel payload atteso da Supabase
     * @sideEffects crea un nuovo record remoto o aggiorna quello esistente con lo stesso id
     * nella tabella `comments`
     * @threadSafety sicura per commenti diversi; sullo stesso commento prevale l'ultima
     * upsert accettata da Supabase
     */
    suspend fun upsertComment(comment: CommentDto) {
        client.from(TABLE_COMMENTS).upsert(comment)
    }

    private companion object {
        /**
         * Nome della tabella PostgREST che contiene i commenti pubblicati sulle pagine.
         *
         * Centralizzare il nome evita stringhe duplicate nelle query e rende più sicuro un
         * eventuale riallineamento futuro con lo schema remoto Supabase. La tabella resta
         * separata da `diary_pages` perché i commenti sono contributi secondari e possono
         * essere sincronizzati o aggiornati con granularità diversa dalla pagina.
         */
        const val TABLE_COMMENTS = "comments"
    }
}
