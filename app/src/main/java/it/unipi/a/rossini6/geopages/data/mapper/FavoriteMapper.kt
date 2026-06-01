package it.unipi.a.rossini6.geopages.data.mapper

import it.unipi.a.rossini6.geopages.data.local.entity.FavoriteEntity
import it.unipi.a.rossini6.geopages.domain.model.Favorite

fun FavoriteEntity.toDomain(): Favorite =
    Favorite(
        id = id,
        userId = userId,
        pageId = pageId,
        createdAt = createdAt,
    )

fun Favorite.toEntity(): FavoriteEntity =
    FavoriteEntity(
        id = id,
        userId = userId,
        pageId = pageId,
        createdAt = createdAt,
    )
