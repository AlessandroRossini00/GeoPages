package it.unipi.a.rossini6.geopages.data.mapper

import it.unipi.a.rossini6.geopages.data.local.entity.CommentEntity
import it.unipi.a.rossini6.geopages.data.local.SyncStatus
import it.unipi.a.rossini6.geopages.domain.model.Comment

/**
 * Converte un commento Room nel modello di dominio.
 *
 * Lo stato di sincronizzazione rimane nel layer data: per il dominio un commento è un
 * contributo alla pagina, non un record operativo della coda di sync. Questo evita che la
 * UI debba conoscere dettagli come upload pendenti o retry.
 *
 * @receiver entity letta dalla cache locale Room
 * @return commento applicativo pronto per use case e UI
 * @sideEffects nessuno
 * @threadSafety pura; non legge né modifica stato condiviso
 */
fun CommentEntity.toDomain(): Comment =
    Comment(
        id = id,
        pageId = pageId,
        authorId = authorId,
        text = text,
        createdAt = createdAt,
    )

/**
 * Converte un commento di dominio in entity Room.
 *
 * Il default `PENDING_UPLOAD` evita di perdere commenti scritti offline: il repository li
 * salva subito e la sync li carica quando possibile.
 *
 * @receiver commento applicativo da salvare nella cache locale
 * @param syncStatus stato operativo da salvare insieme all'entity locale
 * @return entity persistibile in Room
 * @sideEffects nessuno
 * @threadSafety pura; non legge né modifica stato condiviso
 */
fun Comment.toEntity(syncStatus: SyncStatus = SyncStatus.PENDING_UPLOAD): CommentEntity =
    CommentEntity(
        id = id,
        pageId = pageId,
        authorId = authorId,
        text = text,
        createdAt = createdAt,
        syncStatus = syncStatus.name,
    )
