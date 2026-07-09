package it.unipi.a.rossini6.geopages.domain.repository

import it.unipi.a.rossini6.geopages.domain.model.UserProfile

/**
 * Contratto di dominio per la gestione dei profili utente.
 *
 * Il repository separa il profilo applicativo dalla sessione auth: un utente può avere
 * una sessione valida ma un profilo incompleto, oppure un profilo locale in attesa di
 * sincronizzazione. I use case usano questo contratto senza dipendere da Room o Supabase.
 *
 * @sideEffects dipendono dall'implementazione: lettura/scrittura locale, fetch remoto o sync profilo
 * @threadSafety le implementazioni devono essere sicure per accesso da coroutine diverse
 */
interface ProfileRepository {
    /**
     * Recupera il profilo associato all'utente corrente.
     *
     * Il significato di "corrente" è definito dall'implementazione: può derivare da uno
     * store locale, da una sessione remota o da una combinazione offline-first.
     *
     * @return profilo corrente, oppure `null` se non esiste un utente selezionato/autenticato
     * @throws Throwable se lettura locale o recupero remoto falliscono
     * @sideEffects può aggiornare cache locali durante il recupero
     * @threadSafety demandata all'implementazione concreta
     */
    suspend fun getCurrentUser(): UserProfile?

    /**
     * Recupera un profilo tramite identificativo stabile.
     *
     * Usato quando il dominio conosce l'id autore ma non ha già il profilo necessario
     * per mostrare o validare informazioni utente.
     *
     * @param id identificativo del profilo nel dominio applicativo
     * @return profilo trovato, oppure `null` se l'id non è presente
     * @throws Throwable se lettura locale o recupero remoto falliscono
     * @sideEffects può aggiornare cache locali durante il recupero
     * @threadSafety demandata all'implementazione concreta
     */
    suspend fun getById(id: String): UserProfile?

    /**
     * Recupera un profilo tramite username pubblico.
     *
     * Questo contratto serve ai flussi di validazione e ricerca profilo, dove lo username
     * è l'informazione visibile all'utente ma l'id resta la chiave interna.
     *
     * @param username username pubblico normalizzato secondo le regole dei use case
     * @return profilo trovato, oppure `null` se lo username è disponibile/inesistente
     * @throws Throwable se lettura locale o recupero remoto falliscono
     * @sideEffects può aggiornare cache locali durante il recupero
     * @threadSafety demandata all'implementazione concreta
     */
    suspend fun getByUsername(username: String): UserProfile?

    /**
     * Salva il profilo applicativo.
     *
     * La validazione dei campi resta nei use case; il repository si occupa di persistenza
     * e, se previsto, della sincronizzazione o marcatura pending.
     *
     * @param userProfile profilo di dominio da salvare
     * @throws Throwable se persistenza locale o aggiornamento remoto falliscono
     * @sideEffects scrive il profilo nello storage configurato e può aggiornare il current user
     * @threadSafety demandata all'implementazione concreta
     */
    suspend fun saveProfile(userProfile: UserProfile)
}
