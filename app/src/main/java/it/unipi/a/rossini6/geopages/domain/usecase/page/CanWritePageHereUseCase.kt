package it.unipi.a.rossini6.geopages.domain.usecase.page

import it.unipi.a.rossini6.geopages.core.constants.AppConstants
import it.unipi.a.rossini6.geopages.core.location.DistanceCalculator
import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository

/**
 * Verifica se l'utente è abbastanza vicino al diario per scrivere una pagina.
 *
 * Questa regola protegge il concetto dell'app: i contributi alla timeline devono nascere
 * nel luogo reale del diario, non da una posizione arbitraria.
 *
 * @param diaryRepository repository usato per recuperare coordinate e posizione del diario
 * @sideEffects legge il diario richiesto; non modifica dati
 * @threadSafety stateless; sicuro da condividere tra ViewModel/coroutine
 */
class CanWritePageHereUseCase(
    private val diaryRepository: DiaryRepository,
) {
    /**
     * Calcola la distanza tra utente e diario e confronta il raggio massimo di scrittura.
     *
     * @param diaryId identificativo del diario su cui l'utente vuole scrivere
     * @param userLatitude latitudine corrente dell'utente
     * @param userLongitude longitudine corrente dell'utente
     * @return `true` se l'utente è entro il raggio consentito, `false` se è troppo lontano o il diario non esiste
     * @throws Throwable se il repository non riesce a recuperare il diario
     * @sideEffects legge il diario dal repository
     * @threadSafety stateless; sicuro da richiamare da coroutine diverse
     */
    suspend operator fun invoke(
        diaryId: String,
        userLatitude: Double,
        userLongitude: Double,
    ): Boolean {
        val diary = diaryRepository.getDiaryById(diaryId) ?: return false
        val distanceMeters = DistanceCalculator.distanceMeters(
            startLatitude = userLatitude,
            startLongitude = userLongitude,
            endLatitude = diary.latitude,
            endLongitude = diary.longitude,
        )
        return distanceMeters <= AppConstants.PAGE_WRITE_RADIUS_METERS
    }
}
