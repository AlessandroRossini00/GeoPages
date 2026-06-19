package it.unipi.a.rossini6.geopages.domain.usecase.auth
/**
 * Enumerazione usata per rappresentare stati finiti e leggibili nel flusso profile validation error.
 */
enum class ProfileValidationError {
    USERNAME_EMPTY,
    USERNAME_TOO_SHORT,
    USERNAME_TOO_LONG,
    USERNAME_INVALID_CHARACTERS,
    FULL_NAME_EMPTY,
    FULL_NAME_TOO_SHORT,
    FULL_NAME_TOO_LONG,
    BIRTH_DATE_EMPTY,
    BIRTH_DATE_INVALID,
    AVATAR_EMPTY,
}
