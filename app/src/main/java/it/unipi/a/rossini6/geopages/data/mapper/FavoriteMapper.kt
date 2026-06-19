package it.unipi.a.rossini6.geopages.data.mapper

import it.unipi.a.rossini6.geopages.data.local.entity.FavoriteEntity
import it.unipi.a.rossini6.geopages.data.local.SyncStatus
import it.unipi.a.rossini6.geopages.domain.model.Favorite

/**
 * Mapper tra rappresentazioni diverse dello stesso dato, cosi ogni layer resta isolato.
 */
fun FavoriteEntity.toDomain(): Favorite =
    Favorite(
        id = id,
        userId = userId,
        pageId = pageId,
        createdAt = createdAt,
    )

fun Favorite.toEntity(
    syncStatus: SyncStatus = SyncStatus.PENDING_UPLOAD,
    isDeleted: Boolean = false,
): FavoriteEntity =
    FavoriteEntity(
        id = id,
        userId = userId,
        pageId = pageId,
        createdAt = createdAt,
        isDeleted = isDeleted,
        syncStatus = syncStatus.name,
    )
