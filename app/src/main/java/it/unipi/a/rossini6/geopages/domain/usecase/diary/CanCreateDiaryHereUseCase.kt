package it.unipi.a.rossini6.geopages.domain.usecase.diary

import it.unipi.a.rossini6.geopages.core.constants.AppConstants
import it.unipi.a.rossini6.geopages.core.location.DistanceCalculator
import it.unipi.a.rossini6.geopages.domain.repository.DiaryRepository
import kotlinx.coroutines.flow.first

/**
 * Verifica se nella posizione indicata è consentito creare un nuovo diario.
 *
 * La regola evita più diari troppo vicini tra loro, preservando il concetto centrale
 * dell'app: ogni luogo reale dovrebbe avere un diario pubblico di riferimento, non una
 * serie di duplicati nello stesso punto.
 *
 * @param diaryRepository repository usato per leggere i diari già presenti nella cache locale
 * @sideEffects raccoglie il primo valore dal Flow dei diari; non modifica dati
 * @threadSafety stateless; sicuro da condividere tra ViewModel/coroutine
 */
class CanCreateDiaryHereUseCase(
    private val diaryRepository: DiaryRepository,
) {
    /**
     * Controlla se nessun diario esistente cade nel raggio minimo di creazione.
     *
     * @param latitude latitudine della posizione in cui l'utente vuole creare il diario
     * @param longitude longitudine della posizione in cui l'utente vuole creare il diario
     * @return `true` se la posizione è libera rispetto al raggio minimo, `false` se esiste già un diario vicino
     * @throws Throwable se il repository non riesce a fornire l'elenco dei diari
     * @sideEffects legge lo stato corrente dei diari dal repository
     * @threadSafety stateless; la coerenza con creazioni concorrenti dipende dal repository/storage
     */
    suspend operator fun invoke(latitude: Double, longitude: Double): Boolean {
        val diaries = diaryRepository.getDiaries().first()
        return diaries.none { diary ->
            DistanceCalculator.distanceMeters(
                startLatitude = latitude,
                startLongitude = longitude,
                endLatitude = diary.latitude,
                endLongitude = diary.longitude,
            ) < AppConstants.DIARY_CREATION_RADIUS_METERS
        }
    }
}
