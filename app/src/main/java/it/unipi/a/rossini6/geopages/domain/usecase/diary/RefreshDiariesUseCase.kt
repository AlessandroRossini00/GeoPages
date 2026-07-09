package it.unipi.a.rossini6.geopages.domain.usecase.diary

import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository

/**
 * Richiede l'aggiornamento della cache locale dei diari.
 *
 * Il use case tiene i ViewModel separati dalla strategia offline-first: la UI chiede un
 * refresh, mentre il repository decide se è una no-op locale o un recupero remoto con
 * merge nella cache.
 *
 * @param diaryRepository repository responsabile di refresh e cache locale dei diari
 * @sideEffects nessuno direttamente; delega al repository l'aggiornamento dei diari
 * @threadSafety stateless; sicuro da condividere tra ViewModel/coroutine
 */
class RefreshDiariesUseCase(
    private val diaryRepository: DiaryRepository,
) {
    /**
     * Aggiorna tutti i diari disponibili.
     *
     * @throws Throwable se il repository fallisce durante fetch remoto, mapping o aggiornamento cache
     * @sideEffects può aggiornare la cache locale dei diari sincronizzati
     * @threadSafety stateless; la concorrenza del refresh dipende dal repository sottostante
     */
    suspend operator fun invoke() {
        diaryRepository.refreshDiaries()
    }

    /**
     * Aggiorna i diari vicini a una posizione.
     *
     * Questo metodo riduce il lavoro remoto quando la schermata ha già una posizione nota
     * e deve aggiornare solo l'area visibile o rilevante per l'utente.
     *
     * @param latitude latitudine del centro ricerca
     * @param longitude longitudine del centro ricerca
     * @param radiusMeters raggio massimo, espresso in metri
     * @throws Throwable se il repository fallisce durante fetch remoto, mapping o aggiornamento cache
     * @sideEffects può aggiornare la cache locale dei diari sincronizzati nell'area richiesta
     * @threadSafety stateless; la concorrenza del refresh dipende dal repository sottostante
     */
    suspend fun nearby(
        latitude: Double,
        longitude: Double,
        radiusMeters: Double,
    ) {
        diaryRepository.refreshNearbyDiaries(
            latitude = latitude,
            longitude = longitude,
            radiusMeters = radiusMeters,
        )
    }
}
