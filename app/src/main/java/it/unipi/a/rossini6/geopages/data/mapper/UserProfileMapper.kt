package it.unipi.a.rossini6.geopages.data.mapper

import it.unipi.a.rossini6.geopages.data.local.entity.UserProfileEntity
import it.unipi.a.rossini6.geopages.domain.model.UserProfile

/**
 * Converte un profilo Room nel modello di dominio.
 *
 * Questo mapper è il confine tra persistenza locale e dominio: Room può cambiare colonne,
 * indici o annotazioni senza costringere use case e UI a conoscere la struttura della
 * tabella `user_profiles`.
 *
 * @receiver entity letta dalla cache locale Room
 * @return profilo applicativo pronto per use case e UI
 * @sideEffects nessuno
 * @threadSafety pura; non legge né modifica stato condiviso
 */
fun UserProfileEntity.toDomain(): UserProfile =
    UserProfile(
        id = id,
        username = username,
        fullName = fullName,
        birthDate = birthDate,
        avatarUri = avatarUri,
        createdAt = createdAt,
    )

/**
 * Converte un profilo di dominio in entity Room.
 *
 * Centralizzare questa conversione evita che repository e use case costruiscano direttamente
 * entity Room. In questo modo la forma del database locale può evolvere senza propagarsi
 * nel resto dell'app.
 *
 * @receiver profilo applicativo prodotto dal dominio o da un mapper remoto
 * @return entity persistibile in Room
 * @sideEffects nessuno
 * @threadSafety pura; non legge né modifica stato condiviso
 */
fun UserProfile.toEntity(): UserProfileEntity =
    UserProfileEntity(
        id = id,
        username = username,
        fullName = fullName,
        birthDate = birthDate,
        avatarUri = avatarUri,
        createdAt = createdAt,
    )
