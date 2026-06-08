package it.unipi.a.rossini6.geopages.domain.usecase.auth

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
