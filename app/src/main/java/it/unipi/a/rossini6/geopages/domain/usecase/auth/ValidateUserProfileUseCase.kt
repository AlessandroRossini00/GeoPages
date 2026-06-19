package it.unipi.a.rossini6.geopages.domain.usecase.auth

import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.Locale
/**
 * Use case che racchiude una regola applicativa riusabile dai ViewModel.
 * I ViewModel lo usano per non duplicare regole applicative nella UI.
 */
class ValidateUserProfileUseCase {
    operator fun invoke(
        username: String,
        fullName: String,
        birthDate: String,
        avatarUri: String?,
    ): ProfileValidationResult {
        val normalizedUsername = username.trim().lowercase(Locale.US)
        val normalizedFullName = fullName.trim()
        val normalizedBirthDate = birthDate.trim()
        val normalizedAvatarUri = avatarUri?.trim().orEmpty()

        return when {
            normalizedUsername.isBlank() -> invalid(ProfileValidationError.USERNAME_EMPTY)
            normalizedUsername.length < USERNAME_MIN_LENGTH -> invalid(ProfileValidationError.USERNAME_TOO_SHORT)
            normalizedUsername.length > USERNAME_MAX_LENGTH -> invalid(ProfileValidationError.USERNAME_TOO_LONG)
            !USERNAME_REGEX.matches(normalizedUsername) -> invalid(ProfileValidationError.USERNAME_INVALID_CHARACTERS)
            normalizedFullName.isBlank() -> invalid(ProfileValidationError.FULL_NAME_EMPTY)
            normalizedFullName.length < FULL_NAME_MIN_LENGTH -> invalid(ProfileValidationError.FULL_NAME_TOO_SHORT)
            normalizedFullName.length > FULL_NAME_MAX_LENGTH -> invalid(ProfileValidationError.FULL_NAME_TOO_LONG)
            normalizedBirthDate.isBlank() -> invalid(ProfileValidationError.BIRTH_DATE_EMPTY)
            !isValidBirthDate(normalizedBirthDate) -> invalid(ProfileValidationError.BIRTH_DATE_INVALID)
            normalizedAvatarUri.isBlank() -> invalid(ProfileValidationError.AVATAR_EMPTY)
            else -> ProfileValidationResult.Valid(
                username = normalizedUsername,
                fullName = normalizedFullName,
                birthDate = normalizedBirthDate,
                avatarUri = normalizedAvatarUri,
            )
        }
    }

    private fun invalid(error: ProfileValidationError): ProfileValidationResult.Invalid =
        ProfileValidationResult.Invalid(error)

    private fun isValidBirthDate(birthDate: String): Boolean =
        try {
            val parsedBirthDate = LocalDate.parse(birthDate)
            !parsedBirthDate.isAfter(LocalDate.now())
        } catch (_: DateTimeParseException) {
            false
        }

    private companion object {
        const val USERNAME_MIN_LENGTH = 3
        const val USERNAME_MAX_LENGTH = 20
        const val FULL_NAME_MIN_LENGTH = 2
        const val FULL_NAME_MAX_LENGTH = 60
        val USERNAME_REGEX = Regex("^[a-z0-9_]+$")
    }
}
