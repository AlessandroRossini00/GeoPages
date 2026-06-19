package it.unipi.a.rossini6.geopages.domain.usecase.auth
/**
 * Profile Validation Result racchiude una regola applicativa riusabile dai ViewModel.
 */
sealed interface ProfileValidationResult {
    data class Valid(
        val username: String,
        val fullName: String,
        val birthDate: String,
        val avatarUri: String,
    ) : ProfileValidationResult

    data class Invalid(
        val error: ProfileValidationError,
    ) : ProfileValidationResult
}
