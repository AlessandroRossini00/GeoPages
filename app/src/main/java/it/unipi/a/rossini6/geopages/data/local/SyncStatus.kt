package it.unipi.a.rossini6.geopages.data.local

/**
 * Stato locale usato dal repository offline-first per decidere come sincronizzare un record.
 *
 * Questo enum non appartiene al dominio: descrive la relazione tra Room e il remoto.
 * I mapper lo tengono fuori dai modelli applicativi, così use case e UI non dipendono
 * dalla coda di sincronizzazione.
 *
 * @sideEffects nessuno
 * @threadSafety immutabile; sicuro da condividere tra coroutine
 */
enum class SyncStatus {
    /**
     * Record locale già allineato con Supabase.
     *
     * Viene usato anche nelle migration per i dati creati prima dell'introduzione della
     * sincronizzazione, evitando upload retroattivi non intenzionali.
     */
    SYNCED,

    /**
     * Record creato o modificato localmente e non ancora confermato dal remoto.
     *
     * La UI può mostrarlo subito leggendo Room, mentre il repository lo carica quando la
     * rete torna disponibile.
     */
    PENDING_UPLOAD,

    /**
     * Record rimosso localmente ma non ancora cancellato sul remoto.
     *
     * Serve soprattutto per azioni offline: il dato resta tracciabile in Room finché la
     * sincronizzazione non conferma la cancellazione su Supabase.
     */
    PENDING_DELETE,
}
