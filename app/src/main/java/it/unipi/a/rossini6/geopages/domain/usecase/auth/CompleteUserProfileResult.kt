package it.unipi.a.rossini6.geopages.domain.usecase.auth

import it.unipi.a.rossini6.geopages.domain.model.UserProfile

sealed interface CompleteUserProfileResult {
    data class Success(
        val userProfile: UserProfile,
    ) : CompleteUserProfileResult

    data class ValidationError(
        val error: ProfileValidationError,
    ) : CompleteUserProfileResult

    data object UsernameAlreadyUsed : CompleteUserProfileResult
}
