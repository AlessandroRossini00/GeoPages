package it.unipi.a.rossini6.geopages.domain.usecase.auth

import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.Locale

/**
 * Valida e normalizza i campi richiesti per completare un profilo.
 *
 * La validazione vive nel dominio perché gli stessi vincoli devono valere per qualsiasi
 * schermata o flusso che completi un profilo. Il risultato non lancia eccezioni: restituisce
 * un errore tipizzato così la UI può mostrare messaggi localizzati o specifici.
 *
 * @sideEffects nessuno
 * @threadSafety stateless; sicuro da condividere tra ViewModel/coroutine
 */
class ValidateUserProfileUseCase {
    /**
     * Controlla i campi profilo e restituisce valori normalizzati se validi.
     *
     * @param username username pubblico; viene convertito in minuscolo con locale stabile
     * @param fullName nome completo richiesto dal profilo
     * @param birthDate data di nascita nel formato ISO parsabile da `LocalDate`
     * @param avatarUri URI avatar richiesto dal profilo completo
     * @return `Valid` con campi normalizzati oppure `Invalid` con errore di dominio
     * @sideEffects nessuno
     * @threadSafety stateless
     */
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

    /**
     * Verifica che la data sia parsabile e non futura.
     *
     * Una data futura viene trattata come non valida perché non rappresenta una data di
     * nascita applicabile al profilo utente.
     */
    private fun isValidBirthDate(birthDate: String): Boolean =
        try {
            val parsedBirthDate = LocalDate.parse(birthDate)
            !parsedBirthDate.isAfter(LocalDate.now())
        } catch (_: DateTimeParseException) {
            false
        }

    private companion object {
        /**
         * Lunghezza minima dello username pubblico.
         *
         * Evita nomi troppo brevi e poco distinguibili nelle schermate social dell'app.
         */
        const val USERNAME_MIN_LENGTH = 3

        /**
         * Lunghezza massima dello username pubblico.
         *
         * Mantiene username leggibili in toolbar, commenti e liste senza delegare alla UI
         * tagli diversi tra schermate.
         */
        const val USERNAME_MAX_LENGTH = 20

        /**
         * Lunghezza minima del nome completo richiesto in onboarding.
         *
         * Riduce inserimenti accidentali senza imporre una validazione anagrafica rigida.
         */
        const val FULL_NAME_MIN_LENGTH = 2

        /**
         * Lunghezza massima del nome completo.
         *
         * Protegge layout e storage da input eccessivamente lunghi mantenendo un limite
         * applicativo semplice.
         */
        const val FULL_NAME_MAX_LENGTH = 60

        /**
         * Pattern ammesso per username persistiti e ricercabili.
         *
         * Limitarlo ad ASCII minuscolo, numeri e underscore rende stabile il confronto tra
         * locale e remoto ed evita differenze di normalizzazione Unicode.
         */
        val USERNAME_REGEX = Regex("^[a-z0-9_]+$")
    }
}
