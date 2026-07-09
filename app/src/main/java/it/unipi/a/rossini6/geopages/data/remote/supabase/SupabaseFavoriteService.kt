package it.unipi.a.rossini6.geopages.data.remote.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import it.unipi.a.rossini6.geopages.data.remote.dto.FavoriteDto

/**
 * Servizio PostgREST per la tabella remota `favorites`.
 *
 * Il remoto rappresenta solo preferiti attivi confermati. Gli stati locali come
 * `PENDING_UPLOAD`, `PENDING_DELETE` e soft delete appartengono alla cache Room e al
 * repository offline-first; questo servizio espone solo letture, upsert e cancellazioni
 * sulla tabella Supabase.
 *
 * @param client client Supabase condiviso da usare per eseguire query PostgREST sulla
 * tabella remota dei preferiti
 * @sideEffects nessuno a livello di istanza; le funzioni di scrittura modificano la tabella
 * remota `favorites`
 * @threadSafety non mantiene stato mutabile interno; la concorrenza effettiva è gestita
 * dal client Supabase e dai vincoli della tabella remota
 */
class SupabaseFavoriteService(
    private val client: SupabaseClient,
) {
    /**
     * Recupera tutti i preferiti visibili secondo le policy Supabase/RLS.
     *
     * Questa lettura restituisce lo stato remoto confermato e non include informazioni
     * operative locali. Il repository decide come fondere il risultato con eventuali
     * preferiti o cancellazioni ancora pendenti in Room.
     *
     * @return tutti i preferiti remoti visibili all'utente corrente, rappresentati come DTO
     * da convertire poi in modelli locali/domain
     * @throws io.github.jan.supabase.exceptions.HttpRequestException se PostgREST rifiuta
     * la lettura, le policy RLS negano l'accesso o la richiesta non arriva al server
     * @throws io.github.jan.supabase.exceptions.SupabaseEncodingException se la risposta
     * remota non rispetta la forma attesa da `FavoriteDto`
     * @sideEffects nessuno
     * @threadSafety sicura per chiamate concorrenti; legge uno snapshot remoto e non modifica
     * stato locale del servizio
     */
    suspend fun getFavorites(): List<FavoriteDto> =
        client.from(TABLE_FAVORITES)
            .select()
            .decodeList<FavoriteDto>()

    /**
     * Recupera i preferiti remoti di uno specifico utente.
     *
     * Il filtro su `user_id` mantiene il refresh coerente con la schermata Preferiti e
     * impedisce al repository di sostituire dati locali di utenti non coinvolti nella
     * sincronizzazione corrente.
     *
     * @param userId identificativo dell'utente usato per limitare la lettura ai suoi preferiti
     * remoti confermati
     * @return preferiti remoti dell'utente indicato, rappresentati come DTO
     * @throws io.github.jan.supabase.exceptions.HttpRequestException se PostgREST rifiuta
     * la lettura, le policy RLS negano l'accesso o la richiesta non arriva al server
     * @throws io.github.jan.supabase.exceptions.SupabaseEncodingException se la risposta
     * remota non rispetta la forma attesa da `FavoriteDto`
     * @sideEffects nessuno
     * @threadSafety sicura per chiamate concorrenti; legge uno snapshot remoto e non modifica
     * stato locale del servizio
     */
    suspend fun getFavoritesByUserId(userId: String): List<FavoriteDto> =
        client.from(TABLE_FAVORITES)
            .select {
                filter {
                    eq("user_id", userId)
                }
            }
            .decodeList<FavoriteDto>()

    /**
     * Inserisce o aggiorna un preferito remoto.
     *
     * L'id generato localmente rende l'upload ritentabile: se la sync ripete la stessa
     * operazione dopo un errore di rete, l'upsert aggiorna il record esistente invece di
     * creare duplicati. Il vincolo remoto su utente-pagina resta comunque la protezione
     * finale contro duplicati logici.
     *
     * @param favorite DTO completo della relazione utente-pagina da inserire o aggiornare
     * nella tabella remota `favorites`
     * @throws io.github.jan.supabase.exceptions.HttpRequestException se PostgREST rifiuta
     * la scrittura, le policy RLS negano l'operazione o la richiesta non arriva al server
     * @throws io.github.jan.supabase.exceptions.SupabaseEncodingException se `favorite` non
     * può essere serializzato nel payload atteso da Supabase
     * @sideEffects crea un nuovo record remoto o aggiorna quello esistente con lo stesso id
     * nella tabella `favorites`
     * @threadSafety sicura per preferiti diversi; sulla stessa relazione utente-pagina
     * prevale l'ultima upsert accettata da Supabase
     */
    suspend fun upsertFavorite(favorite: FavoriteDto) {
        client.from(TABLE_FAVORITES).upsert(favorite)
    }

    /**
     * Rimuove un preferito dalla tabella remota.
     *
     * Il remoto non conserva soft delete per i preferiti: quando la cancellazione arriva
     * a Supabase, il record attivo viene eliminato dalla tabella. La soft delete resta
     * locale solo per ricordare una rimozione effettuata offline finché la sync non la
     * conferma.
     *
     * @param userId identificativo dell'utente proprietario del preferito da eliminare
     * @param pageId identificativo della pagina rimossa dai preferiti dell'utente
     * @throws io.github.jan.supabase.exceptions.HttpRequestException se PostgREST rifiuta
     * la cancellazione, le policy RLS negano l'operazione o la richiesta non arriva al server
     * @sideEffects elimina dalla tabella `favorites` il record remoto che collega `userId`
     * e `pageId`, se esiste
     * @threadSafety sicura per relazioni utente-pagina diverse; sulla stessa relazione
     * prevale l'ultima operazione accettata da Supabase
     */
    suspend fun deleteFavorite(userId: String, pageId: String) {
        client.from(TABLE_FAVORITES).delete {
            filter {
                eq("user_id", userId)
                eq("page_id", pageId)
            }
        }
    }

    private companion object {
        /**
         * Nome della tabella PostgREST che contiene i preferiti confermati sul remoto.
         *
         * Centralizzare il nome evita stringhe duplicate nelle query e rende più sicuro un
         * eventuale riallineamento futuro con lo schema remoto Supabase. La tabella contiene
         * solo relazioni utente-pagina attive: eventuali cancellazioni offline restano in
         * Room finché la sincronizzazione non elimina il record remoto.
         */
        const val TABLE_FAVORITES = "favorites"
    }
}
