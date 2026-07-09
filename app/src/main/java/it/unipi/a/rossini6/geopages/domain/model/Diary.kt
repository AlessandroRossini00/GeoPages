package it.unipi.a.rossini6.geopages.domain.model

/**
 * Diario pubblico associato a un luogo reale.
 *
 * Questo modello appartiene al dominio: non contiene dettagli Room, DTO Supabase o
 * formattazioni UI. Gli identificativi sono stringhe per mantenere compatibilità con
 * la sincronizzazione offline-first e con record creati prima dell'upload remoto.
 *
 * @property id identificativo stabile del diario, generato lato client
 * @property createdBy identificativo dell'utente che ha creato il diario
 * @property coverImageUri URI della cover obbligatoria scattata dall'app
 * @property latitude latitudine del luogo a cui il diario è vincolato
 * @property longitude longitudine del luogo a cui il diario è vincolato
 * @property address indirizzo descrittivo opzionale, usato solo come supporto visuale
 * @property createdAt timestamp di creazione usato per ordinamento e sincronizzazione
 * @sideEffects nessuno; modello immutabile
 * @threadSafety sicuro da condividere tra coroutine perché immutabile
 */
data class Diary(
    val id: String,
    val createdBy: String,
    val coverImageUri: String,
    val latitude: Double,
    val longitude: Double,
    val address: String?,
    val createdAt: Long,
)
