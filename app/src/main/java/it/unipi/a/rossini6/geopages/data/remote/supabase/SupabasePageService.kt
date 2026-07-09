package it.unipi.a.rossini6.geopages.data.remote.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import it.unipi.a.rossini6.geopages.data.remote.dto.DiaryPageDto

/**
 * Servizio PostgREST per la tabella remota `diary_pages`.
 *
 * Il servizio espone solo il contratto remoto delle pagine. Regole applicative come
 * distanza dal diario, limite di una pagina al giorno, merge con Room e upload dei media
 * restano nei use case e nei repository offline-first.
 *
 * @param client client Supabase condiviso da usare per eseguire query PostgREST sulla
 * tabella remota delle pagine
 * @sideEffects nessuno a livello di istanza; le funzioni di scrittura modificano la tabella
 * remota `diary_pages`
 * @threadSafety non mantiene stato mutabile interno; la concorrenza effettiva è gestita
 * dal client Supabase e dai vincoli della tabella remota
 */
class SupabasePageService(
    private val client: SupabaseClient,
) {
    /**
     * Recupera tutte le pagine visibili secondo le policy Supabase/RLS.
     *
     * Questa lettura restituisce uno snapshot remoto ampio e non applica alcuna logica di
     * timeline locale. I repository decidono se usarla per refresh globali o preferire
     * query più ristrette per diario.
     *
     * @return tutte le pagine remote visibili all'utente corrente, rappresentate come DTO
     * da convertire poi in modelli locali/domain
     * @throws io.github.jan.supabase.exceptions.HttpRequestException se PostgREST rifiuta
     * la lettura, le policy RLS negano l'accesso o la richiesta non arriva al server
     * @throws io.github.jan.supabase.exceptions.SupabaseEncodingException se la risposta
     * remota non rispetta la forma attesa da `DiaryPageDto`
     * @sideEffects nessuno
     * @threadSafety sicura per chiamate concorrenti; legge uno snapshot remoto e non modifica
     * stato locale del servizio
     */
    suspend fun getPages(): List<DiaryPageDto> =
        client.from(TABLE_DIARY_PAGES)
            .select()
            .decodeList<DiaryPageDto>()

    /**
     * Recupera la timeline remota di un diario.
     *
     * Il filtro su `diary_id` mantiene il refresh allineato alla schermata di dettaglio
     * diario e permette al repository locale di sostituire solo le pagine sincronizzate
     * di quel diario, senza toccare timeline non coinvolte.
     *
     * @param diaryId identificativo del diario padre usato per limitare la lettura alla sua timeline
     * @return pagine remote appartenenti al diario indicato, rappresentate come DTO
     * @throws io.github.jan.supabase.exceptions.HttpRequestException se PostgREST rifiuta
     * la lettura, le policy RLS negano l'accesso o la richiesta non arriva al server
     * @throws io.github.jan.supabase.exceptions.SupabaseEncodingException se la risposta
     * remota non rispetta la forma attesa da `DiaryPageDto`
     * @sideEffects nessuno
     * @threadSafety sicura per chiamate concorrenti; legge uno snapshot remoto e non modifica
     * stato locale del servizio
     */
    suspend fun getPagesByDiaryId(diaryId: String): List<DiaryPageDto> =
        client.from(TABLE_DIARY_PAGES)
            .select {
                filter {
                    eq("diary_id", diaryId)
                }
            }
            .decodeList<DiaryPageDto>()

    /**
     * Recupera una pagina remota tramite id.
     *
     * `decodeSingleOrNull` mantiene separata l'assenza del record dagli errori remoti:
     * se la pagina non esiste o non è visibile ritorna `null`, mentre rete, RLS o
     * decodifica non valida vengono propagati al repository.
     *
     * @param id identificativo stabile della pagina, generato localmente e condiviso con Supabase
     * @return pagina remota corrispondente all'id, oppure `null` se il record non esiste o
     * non è visibile all'utente corrente
     * @throws io.github.jan.supabase.exceptions.HttpRequestException se PostgREST rifiuta
     * la lettura, le policy RLS negano l'accesso o la richiesta non arriva al server
     * @throws io.github.jan.supabase.exceptions.SupabaseEncodingException se la risposta
     * remota non rispetta la forma attesa da `DiaryPageDto`
     * @sideEffects nessuno
     * @threadSafety sicura per chiamate concorrenti; legge uno snapshot remoto e non modifica
     * stato locale del servizio
     */
    suspend fun getPageById(id: String): DiaryPageDto? =
        client.from(TABLE_DIARY_PAGES)
            .select {
                filter {
                    eq("id", id)
                }
            }
            .decodeSingleOrNull<DiaryPageDto>()

    /**
     * Inserisce o aggiorna una pagina remota.
     *
     * L'id generato localmente rende l'operazione ritentabile: se la sync ripete l'upload
     * dopo un errore di rete, l'upsert aggiorna lo stesso record invece di duplicare la
     * pagina. Immagini e audio opzionali devono essere già stati caricati su Storage; qui
     * si persistono solo riferimenti remoti e metadati.
     *
     * @param page DTO completo della pagina da inserire o aggiornare nella tabella remota
     * `diary_pages`
     * @throws io.github.jan.supabase.exceptions.HttpRequestException se PostgREST rifiuta
     * la scrittura, le policy RLS negano l'operazione o la richiesta non arriva al server
     * @throws io.github.jan.supabase.exceptions.SupabaseEncodingException se `page` non può
     * essere serializzato nel payload atteso da Supabase
     * @sideEffects crea un nuovo record remoto o aggiorna quello esistente con lo stesso id
     * nella tabella `diary_pages`
     * @threadSafety sicura per pagine diverse; sulla stessa pagina prevale l'ultima upsert
     * accettata da Supabase
     */
    suspend fun upsertPage(page: DiaryPageDto) {
        client.from(TABLE_DIARY_PAGES).upsert(page)
    }

    private companion object {
        /**
         * Nome della tabella PostgREST che contiene le pagine dei diari.
         *
         * Centralizzare il nome evita stringhe duplicate nelle query e rende più sicuro un
         * eventuale riallineamento futuro con lo schema remoto Supabase. La tabella resta
         * separata da `diaries` perché una pagina è un contributo giornaliero alla timeline,
         * non il contenitore geografico principale.
         */
        const val TABLE_DIARY_PAGES = "diary_pages"
    }
}
