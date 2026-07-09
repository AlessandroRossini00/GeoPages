package it.unipi.a.rossini6.geopages.data.remote.supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import it.unipi.a.rossini6.geopages.data.remote.dto.DiaryDto

/**
 * Servizio PostgREST per la tabella remota `diaries`.
 *
 * Il servizio resta limitato al contratto remoto: lavora con DTO, non conosce Room e non
 * normalizza media locali. Mapping, cache offline-first, upload della cover e filtri
 * geografici di dominio restano responsabilità dei repository superiori.
 *
 * @param client client Supabase condiviso da usare per eseguire query PostgREST sulla
 * tabella remota dei diari
 * @sideEffects nessuno a livello di istanza; le funzioni di scrittura modificano la tabella
 * remota `diaries`
 * @threadSafety non mantiene stato mutabile interno; la concorrenza effettiva è gestita
 * dal client Supabase e dai vincoli della tabella remota
 */
class SupabaseDiaryService(
    private val client: SupabaseClient,
) {
    /**
     * Recupera tutti i diari visibili secondo le policy Supabase/RLS.
     *
     * Questa lettura rappresenta uno snapshot remoto completo per l'utente corrente. Il
     * service non decide come fondere questo risultato con Room: propagare eventuali errori
     * permette al repository offline-first di scegliere se ritentare o mantenere la cache.
     *
     * @return tutti i diari remoti visibili all'utente corrente, rappresentati come DTO da
     * convertire poi in modelli locali/domain
     * @throws io.github.jan.supabase.exceptions.HttpRequestException se PostgREST rifiuta
     * la lettura, le policy RLS negano l'accesso o la richiesta non arriva al server
     * @throws io.github.jan.supabase.exceptions.SupabaseEncodingException se la risposta
     * remota non rispetta la forma attesa da `DiaryDto`
     * @sideEffects nessuno
     * @threadSafety sicura per chiamate concorrenti; legge uno snapshot remoto e non modifica
     * stato locale del servizio
     */
    suspend fun getDiaries(): List<DiaryDto> =
        client.from(TABLE_DIARIES)
            .select()
            .decodeList<DiaryDto>()

    /**
     * Recupera i diari candidati dentro una bounding box geografica.
     *
     * Il filtro remoto è rettangolare perché PostgREST lo esprime con operatori semplici
     * su latitudine e longitudine. La distanza circolare reale non viene calcolata qui:
     * resta nel repository, dove può usare le regole di dominio e il `DistanceCalculator`.
     *
     * @param minLatitude limite sud della bounding box usata come filtro preliminare remoto
     * @param maxLatitude limite nord della bounding box usata come filtro preliminare remoto
     * @param minLongitude limite ovest della bounding box usata come filtro preliminare remoto
     * @param maxLongitude limite est della bounding box usata come filtro preliminare remoto
     * @return diari remoti candidati nell'area, non ancora filtrati per distanza esatta
     * @throws io.github.jan.supabase.exceptions.HttpRequestException se PostgREST rifiuta
     * la lettura, le policy RLS negano l'accesso o la richiesta non arriva al server
     * @throws io.github.jan.supabase.exceptions.SupabaseEncodingException se la risposta
     * remota non rispetta la forma attesa da `DiaryDto`
     * @sideEffects nessuno
     * @threadSafety sicura per chiamate concorrenti; legge uno snapshot remoto e non modifica
     * stato locale del servizio
     * @complexity delegata al database remoto; dipende dagli indici disponibili su
     * `latitude` e `longitude`
     */
    suspend fun getDiariesInBounds(
        minLatitude: Double,
        maxLatitude: Double,
        minLongitude: Double,
        maxLongitude: Double,
    ): List<DiaryDto> =
        client.from(TABLE_DIARIES)
            .select {
                filter {
                    gte("latitude", minLatitude)
                    lte("latitude", maxLatitude)
                    gte("longitude", minLongitude)
                    lte("longitude", maxLongitude)
                }
            }
            .decodeList<DiaryDto>()

    /**
     * Recupera un singolo diario remoto tramite id.
     *
     * `decodeSingleOrNull` mantiene esplicita la differenza tra record non presente/non
     * visibile e errore remoto: l'assenza diventa `null`, mentre rete, RLS o decodifica
     * non valida restano eccezioni propagate al repository.
     *
     * @param id identificativo stabile del diario, generato localmente e condiviso con Supabase
     * @return diario remoto corrispondente all'id, oppure `null` se il record non esiste o
     * non è visibile all'utente corrente
     * @throws io.github.jan.supabase.exceptions.HttpRequestException se PostgREST rifiuta
     * la lettura, le policy RLS negano l'accesso o la richiesta non arriva al server
     * @throws io.github.jan.supabase.exceptions.SupabaseEncodingException se la risposta
     * remota non rispetta la forma attesa da `DiaryDto`
     * @sideEffects nessuno
     * @threadSafety sicura per chiamate concorrenti; legge uno snapshot remoto e non modifica
     * stato locale del servizio
     */
    suspend fun getDiaryById(id: String): DiaryDto? =
        client.from(TABLE_DIARIES)
            .select {
                filter {
                    eq("id", id)
                }
            }
            .decodeSingleOrNull<DiaryDto>()

    /**
     * Inserisce o aggiorna un diario remoto.
     *
     * L'operazione è idempotente perché il diario usa un id generato dall'app prima della
     * sincronizzazione: ripetere un upload dopo un errore di rete aggiorna lo stesso record
     * invece di crearne uno duplicato.
     *
     * IMPORTANTE: il DTO deve già contenere un URL remoto per la cover. Salvare URI locali
     * come `content://` renderebbe il diario non visualizzabile dagli altri dispositivi.
     *
     * @param diary DTO completo del diario da inserire o aggiornare nella tabella remota
     * `diaries`; la cover deve essere già stata caricata su Supabase Storage
     * @throws IllegalArgumentException se `diary.coverImageUri` è ancora un URI locale e
     * quindi non sarebbe utilizzabile da altri dispositivi
     * @throws io.github.jan.supabase.exceptions.HttpRequestException se PostgREST rifiuta
     * la scrittura, le policy RLS negano l'operazione o la richiesta non arriva al server
     * @throws io.github.jan.supabase.exceptions.SupabaseEncodingException se `diary` non
     * può essere serializzato nel payload atteso da Supabase
     * @sideEffects crea un nuovo record remoto o aggiorna quello esistente con lo stesso id
     * nella tabella `diaries`
     * @threadSafety sicura per diari diversi; sullo stesso diario prevale l'ultima upsert
     * accettata da Supabase
     */
    suspend fun upsertDiary(diary: DiaryDto) {
        require(diary.coverImageUri.startsWith("http://") || diary.coverImageUri.startsWith("https://")) {
            "La cover remota del diario deve essere un URL Supabase Storage."
        }
        client.from(TABLE_DIARIES).upsert(diary)
    }

    private companion object {
        /**
         * Nome della tabella PostgREST che contiene i diari pubblici geolocalizzati.
         *
         * Centralizzare il nome evita stringhe duplicate nelle query e rende più sicuro un
         * eventuale riallineamento futuro con lo schema remoto Supabase. La tabella contiene
         * il contenitore geografico principale: le pagine, i commenti e i preferiti restano
         * in tabelle dedicate perché hanno ciclo di vita e regole di sincronizzazione diverse.
         */
        const val TABLE_DIARIES = "diaries"
    }
}
