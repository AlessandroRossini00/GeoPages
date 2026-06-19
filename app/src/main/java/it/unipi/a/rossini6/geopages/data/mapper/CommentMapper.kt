package it.unipi.a.rossini6.geopages.data.mapper

import it.unipi.a.rossini6.geopages.data.local.entity.CommentEntity
import it.unipi.a.rossini6.geopages.data.local.SyncStatus
import it.unipi.a.rossini6.geopages.domain.model.Comment

/**
 * Mapper tra rappresentazioni diverse dello stesso dato, cosi ogni layer resta isolato.
 */
fun CommentEntity.toDomain(): Comment =
    Comment(
        id = id,
        pageId = pageId,
        authorId = authorId,
        text = text,
        createdAt = createdAt,
    )

fun Comment.toEntity(syncStatus: SyncStatus = SyncStatus.PENDING_UPLOAD): CommentEntity =
    CommentEntity(
        id = id,
        pageId = pageId,
        authorId = authorId,
        text = text,
        createdAt = createdAt,
        syncStatus = syncStatus.name,
    )
