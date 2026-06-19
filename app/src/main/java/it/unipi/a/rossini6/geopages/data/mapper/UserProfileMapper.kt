package it.unipi.a.rossini6.geopages.data.mapper

import it.unipi.a.rossini6.geopages.data.local.entity.UserProfileEntity
import it.unipi.a.rossini6.geopages.domain.model.UserProfile

/**
 * Mapper tra rappresentazioni diverse dello stesso dato, cosi ogni layer resta isolato.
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

fun UserProfile.toEntity(): UserProfileEntity =
    UserProfileEntity(
        id = id,
        username = username,
        fullName = fullName,
        birthDate = birthDate,
        avatarUri = avatarUri,
        createdAt = createdAt,
    )
