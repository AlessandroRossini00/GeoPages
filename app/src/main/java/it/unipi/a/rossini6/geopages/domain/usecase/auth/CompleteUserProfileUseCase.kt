package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.core.utils.IdGenerator
import it.unipi.a.rossini6.geopages.domain.model.UserProfile
import it.unipi.a.rossini6.geopages.domain.repository.ProfileRepository
/**
 * Use case che racchiude una regola applicativa riusabile dai ViewModel.
 * I ViewModel lo usano per non duplicare regole applicative nella UI.
 */
class CompleteUserProfileUseCase(
    private val profileRepository: ProfileRepository,
    private val validateUserProfile: ValidateUserProfileUseCase,
) {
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
