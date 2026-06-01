package it.unipi.a.rossini6.geopages.data.mapper

import it.unipi.a.rossini6.geopages.data.local.entity.CommentEntity
import it.unipi.a.rossini6.geopages.domain.model.Comment

fun CommentEntity.toDomain(): Comment =
    Comment(
        id = id,
        pageId = pageId,
        authorId = authorId,
        text = text,
        createdAt = createdAt,
    )

fun Comment.toEntity(): CommentEntity =
    CommentEntity(
        id = id,
        pageId = pageId,
        authorId = authorId,
        text = text,
        createdAt = createdAt,
    )
