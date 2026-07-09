package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.core.utils.IdGenerator
import it.unipi.a.rossini6.geopages.domain.model.UserProfile
import it.unipi.a.rossini6.geopages.domain.repository.ProfileRepository

/**
 * Completa o aggiorna il profilo applicativo dell'utente.
 *
 * Il use case centralizza validazione, controllo di unicità dello username e creazione
 * di un profilo draft quando non esiste ancora un profilo corrente. In questo modo la UI
 * riceve un risultato esplicito senza conoscere query repository o regole di onboarding.
 *
 * @param profileRepository repository usato per leggere username esistenti e salvare il profilo
 * @param validateUserProfile use case che normalizza e valida i campi inseriti dall'utente
 * @sideEffects può creare o aggiornare un profilo tramite il repository
 * @threadSafety stateless; chiamate concorrenti sullo stesso username dipendono dai vincoli del repository
 */
class CompleteUserProfileUseCase(
    private val profileRepository: ProfileRepository,
    private val validateUserProfile: ValidateUserProfileUseCase,
) {
    /**
     * Valida i campi profilo e salva il profilo completo se lo username è disponibile.
     *
     * @param currentProfile profilo già associato all'utente, oppure `null` se va creato un draft
     * @param username username pubblico richiesto dall'utente
     * @param fullName nome completo richiesto dal flusso di onboarding
     * @param birthDate data di nascita nel formato ISO atteso dalla validazione
     * @param avatarUri URI dell'avatar scelto o prodotto dal flusso profilo
     * @return risultato esplicito del completamento profilo
     * @throws Throwable se il repository fallisce durante controllo username o salvataggio
     * @sideEffects può salvare un profilo nuovo o aggiornato
     * @threadSafety stateless; l'unicità reale dello username deve essere protetta dal repository/storage
     */
    suspend operator fun invoke(
        currentProfile: UserProfile?,
        username: String,
        fullName: String,
        birthDate: String,
        avatarUri: String?,
    ): CompleteUserProfileResult {
        val validation = validateUserProfile(
            username = username,
            fullName = fullName,
            birthDate = birthDate,
            avatarUri = avatarUri,
        )
        if (validation is ProfileValidationResult.Invalid) {
            return CompleteUserProfileResult.ValidationError(validation.error)
        }

        val validProfile = validation as ProfileValidationResult.Valid
        val baseProfile = currentProfile ?: createDraftProfile()
        val existingProfile = profileRepository.getByUsername(validProfile.username)
        if (existingProfile != null && existingProfile.id != baseProfile.id) {
            return CompleteUserProfileResult.UsernameAlreadyUsed
        }

        val completedProfile = baseProfile.copy(
            username = validProfile.username,
            fullName = validProfile.fullName,
            birthDate = validProfile.birthDate,
            avatarUri = validProfile.avatarUri,
        )
        profileRepository.saveProfile(completedProfile)
        return CompleteUserProfileResult.Success(completedProfile)
    }

    /**
     * Crea una base profilo quando l'utente non ha ancora un record applicativo.
     *
     * Il draft resta incompleto fino al salvataggio dei campi validati; questo permette di
     * mantenere un id stabile anche nel flusso locale/offline.
     */
    private fun createDraftProfile(): UserProfile =
        UserProfile(
            id = IdGenerator.generateId(),
            username = "",
            fullName = null,
            birthDate = null,
            avatarUri = null,
            createdAt = System.currentTimeMillis(),
        )
}
