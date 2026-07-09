package it.unipi.a.rossini6.geopages.domain.usecase.auth

/**
 * Errori di dominio prodotti dalla validazione del profilo.
 *
 * L'enum evita di restituire stringhe già formattate dal dominio: la UI può tradurre ogni
 * caso nel messaggio più adatto senza duplicare le regole di validazione.
 */
enum class ProfileValidationError {
    /** Username assente dopo normalizzazione. */
    USERNAME_EMPTY,

    /** Username più corto del limite minimo accettato. */
    USERNAME_TOO_SHORT,

    /** Username più lungo del limite massimo accettato. */
    USERNAME_TOO_LONG,

    /** Username con caratteri non ammessi dal dominio. */
    USERNAME_INVALID_CHARACTERS,

    /** Nome completo assente dopo normalizzazione. */
    FULL_NAME_EMPTY,

    /** Nome completo più corto del limite minimo accettato. */
    FULL_NAME_TOO_SHORT,

    /** Nome completo più lungo del limite massimo accettato. */
    FULL_NAME_TOO_LONG,

    /** Data di nascita assente dopo normalizzazione. */
    BIRTH_DATE_EMPTY,

    /** Data di nascita non parsabile o futura. */
    BIRTH_DATE_INVALID,

    /** Avatar assente, quindi profilo non completabile. */
    AVATAR_EMPTY,
}
