package it.unipi.a.rossini6.geopages.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Contratto di serializzazione del profilo utente nella tabella remota `profiles`.
 *
 * Questo tipo resta confinato al data layer: repository e mapper lo usano per parlare con
 * Supabase, mentre dominio e UI lavorano con `UserProfile`. I nomi annotati con
 * `@SerialName` mantengono esplicito il mapping tra convenzioni Kotlin camelCase e colonne
 * remote snake_case, senza far dipendere il dominio dallo schema del database remoto.
 *
 * @property id identificativo Supabase Auth dell'utente, usato anche come chiave primaria
 * del profilo applicativo
 * @property username nome pubblico normalizzato usato per ricerca e visualizzazione
 * @property fullName nome completo opzionale; assente quando l'utente non lo ha fornito
 * @property birthDate data di nascita opzionale nel formato persistito dallo schema remoto
 * @property avatarUri riferimento all'avatar già normalizzato dal layer media/storage
 * @property createdAt timestamp di creazione usato per ordinamenti e riconciliazione offline-first
 * @sideEffects nessuno
 * @threadSafety immutabile; sicuro da condividere tra coroutine dopo la creazione
 */
@Serializable
data class UserProfileDto(
    val id: String,
    val username: String,
    @SerialName("full_name")
    val fullName: String? = null,
    @SerialName("birth_date")
    val birthDate: String? = null,
    @SerialName("avatar_uri")
    val avatarUri: String? = null,
    @SerialName("created_at")
    val createdAt: Long,
)
