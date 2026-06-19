package it.unipi.a.rossini6.geopages.data.local
/**
 * Enumerazione usata per rappresentare stati finiti e leggibili nel flusso sync status.
 */
enum class SyncStatus {
    SYNCED,
    PENDING_UPLOAD,
    PENDING_DELETE,
}
