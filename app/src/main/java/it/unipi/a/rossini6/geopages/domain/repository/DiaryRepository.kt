package it.unipi.a.rossini6.geopages.domain.repository

import it.unipi.a.rossini6.geopages.domain.model.Diary
import kotlinx.coroutines.flow.Flow

/**
 * Contratto di dominio per leggere, creare e aggiornare i diari.
 *
 * I diari sono il contenuto radice dell'app: repository concreti possono essere solo
 * locali o offline-first, ma i use case devono vedere lo stesso contratto. Le regole
 * geografiche, come il raggio minimo tra diari, restano nei use case.
 *
 * @sideEffects dipendono dall'implementazione: osservazione Room, refresh remoto,
 * salvataggio locale o richiesta di sincronizzazione
 * @threadSafety le implementazioni devono supportare chiamate da coroutine diverse
 */
interface DiaryRepository {
    /**
     * Osserva l'elenco dei diari disponibili localmente.
     *
     * Il Flow rappresenta la sorgente che la UI deve mostrare. Anche nelle implementazioni
     * remote/offline-first, il dato osservabile dovrebbe arrivare dalla cache locale per
     * mantenere l'app reattiva.
     *
     * @return stream dei diari ordinati secondo la strategia dell'implementazione
     * @sideEffects nessuno finché il Flow non viene raccolto
     * @threadSafety sicuro per più collector se l'implementazione sottostante lo supporta
     */
    fun getDiaries(): Flow<List<Diary>>

    /**
     * Osserva il numero aggregato di record in attesa di sincronizzazione.
     *
     * Il conteggio serve alla UI per mostrare lo stato offline-first senza esporre quali
     * tabelle o record siano pendenti.
     *
     * @return stream del numero totale di operazioni locali non ancora confermate da remoto
     * @sideEffects nessuno finché il Flow non viene raccolto
     * @threadSafety sicuro per più collector se l'implementazione sottostante lo supporta
     */
    fun observePendingSyncCount(): Flow<Int>

    /**
     * Aggiorna la cache locale dei diari dalla sorgente remota, se disponibile.
     *
     * Nelle implementazioni solo locali può essere una no-op. Nei repository offline-first
     * deve preservare i record locali pending per non perdere modifiche non ancora inviate.
     *
     * @throws Throwable se fetch remoto, mapping o aggiornamento cache falliscono
     * @sideEffects può leggere da remoto e sostituire/aggiornare record locali sincronizzati
     * @threadSafety demandata all'implementazione concreta
     */
    suspend fun refreshDiaries()

    /**
     * Aggiorna la cache locale limitando il refresh ai diari vicini a una posizione.
     *
     * Il filtro geografico riduce dati e traffico quando la schermata mappa deve mostrare
     * solo contenuti rilevanti attorno all'utente.
     *
     * @param latitude latitudine del centro ricerca
     * @param longitude longitudine del centro ricerca
     * @param radiusMeters raggio massimo, espresso in metri
     * @throws Throwable se fetch remoto, mapping o aggiornamento cache falliscono
     * @sideEffects può aggiornare la cache locale dei diari sincronizzati
     * @threadSafety demandata all'implementazione concreta
     */
    suspend fun refreshNearbyDiaries(
        latitude: Double,
        longitude: Double,
        radiusMeters: Double,
    )

    /**
     * Recupera un diario tramite identificativo stabile.
     *
     * I use case usano questa funzione per validare regole su un diario specifico, per
     * esempio distanza dal luogo o apertura del dettaglio.
     *
     * @param id identificativo del diario
     * @return diario trovato, oppure `null` se non esiste nella sorgente disponibile
     * @throws Throwable se lettura locale o recupero remoto falliscono
     * @sideEffects può aggiornare cache locali nelle implementazioni offline-first
     * @threadSafety demandata all'implementazione concreta
     */
    suspend fun getDiaryById(id: String): Diary?

    /**
     * Crea un nuovo diario nel repository.
     *
     * La funzione riceve un modello già validato dai use case. L'implementazione decide se
     * salvare solo localmente, inviare subito al remoto o marcarlo come pending upload.
     *
     * @param diary diario di dominio da persistere
     * @throws Throwable se salvataggio locale, media o sync immediata falliscono
     * @sideEffects scrive il diario e può richiedere una sincronizzazione remota
     * @threadSafety demandata all'implementazione concreta
     */
    suspend fun createDiary(diary: Diary)
}
