package it.unipi.a.rossini6.geopages.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Rappresentazione Room del profilo utente salvato localmente.
 *
 * Questa entity descrive lo schema SQLite, non il modello usato da use case e UI. Il vincolo
 * unico su `username` protegge la coerenza locale anche quando l'app lavora offline e non può
 * chiedere subito conferma al remoto.
 *
 * @property id identificativo del profilo, allineato all'id Auth quando il profilo arriva da Supabase
 * @property username nome pubblico normalizzato e unico nella cache locale
 * @property fullName nome completo opzionale fornito dall'utente
 * @property birthDate data di nascita opzionale nel formato persistito dall'app
 * @property avatarUri riferimento all'avatar usato localmente o sincronizzato dal layer media
 * @property createdAt timestamp di creazione usato per ordinamenti e riconciliazione
 * @sideEffects nessuno
 * @threadSafety immutabile; sicura da condividere tra coroutine dopo la creazione
 */
@Entity(
    tableName = "user_profiles",
    indices = [
        Index(value = ["username"], unique = true),
    ],
)
data class UserProfileEntity(
    @PrimaryKey val id: String,
    val username: String,
    val fullName: String?,
    val birthDate: String?,
    val avatarUri: String?,
    val createdAt: Long,
)
