package it.unipi.a.rossini6.geopages.domain.usecase.diary

import it.unipi.a.rossini6.geopages.core.constants.AppConstants
import it.unipi.a.rossini6.geopages.core.location.DistanceCalculator
import it.unipi.a.rossini6.geopages.domain.model.Diary
import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Filtra i diari osservabili in base alla distanza da una posizione.
 *
 * Il filtro resta nel dominio perché definisce cosa significa "diario vicino" per la
 * mappa e per le schermate basate sulla posizione. Il repository fornisce la sorgente
 * osservabile, mentre questo use case applica la regola geografica.
 *
 * @param diaryRepository repository che espone i diari osservabili
 * @sideEffects nessuno finché il Flow restituito non viene raccolto
 * @threadSafety stateless; sicuro da condividere tra ViewModel/coroutine
 */
class GetNearbyDiariesUseCase(
    private val diaryRepository: DiaryRepository,
) {
    /**
     * Osserva i diari entro il raggio indicato.
     *
     * @param latitude latitudine del centro ricerca
     * @param longitude longitudine del centro ricerca
     * @param radiusMeters raggio massimo, espresso in metri
     * @return stream dei diari filtrati per distanza
     * @sideEffects nessuno finché il Flow non viene raccolto
     * @threadSafety sicuro per più collector se il repository sottostante lo supporta
     */
    operator fun invoke(
        latitude: Double,
        longitude: Double,
        radiusMeters: Double = AppConstants.DIARY_SEARCH_RADIUS_METERS,
    ): Flow<List<Diary>> =
        diaryRepository.getDiaries().map { diaries ->
            diaries.filter { diary ->
                DistanceCalculator.distanceMeters(
                    startLatitude = latitude,
                    startLongitude = longitude,
                    endLatitude = diary.latitude,
                    endLongitude = diary.longitude,
                ) <= radiusMeters
            }
        }
}
