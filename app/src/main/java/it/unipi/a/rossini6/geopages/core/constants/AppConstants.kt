package it.unipi.a.rossini6.geopages.core.constants

/**
 * Oggetto singleton che centralizza le regole numeriche condivise del dominio GeoPages.
 */
object AppConstants {
    /** Distanza minima tra due diari pubblici nello stesso luogo. */
    const val DIARY_CREATION_RADIUS_METERS = 80.0

    /** Distanza massima dal diario entro cui un utente può aggiungere una pagina. */
    const val PAGE_WRITE_RADIUS_METERS = 50.0

    /** Raggio predefinito usato per caricare diari vicini alla posizione corrente. */
    const val DIARY_SEARCH_RADIUS_METERS = 1000.0
}
