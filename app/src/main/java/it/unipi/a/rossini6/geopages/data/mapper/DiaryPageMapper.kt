package it.unipi.a.rossini6.geopages.data.mapper

import it.unipi.a.rossini6.geopages.data.local.entity.DiaryPageEntity
import it.unipi.a.rossini6.geopages.data.local.SyncStatus
import it.unipi.a.rossini6.geopages.domain.model.DiaryPage

/**
 * Converte una pagina Room nel modello di dominio.
 *
 * I metadati locali di sincronizzazione restano fuori dal dominio per evitare che use case
 * e UI dipendano dalla strategia offline-first del database. Il dominio deve sapere cosa
 * mostrare e quali regole applicare, non se il record è già stato caricato su Supabase.
 *
 * @receiver entity letta dalla cache locale Room
 * @return pagina applicativa pronta per use case e UI
 * @sideEffects nessuno
 * @threadSafety pura; non legge né modifica stato condiviso
 */
fun DiaryPageEntity.toDomain(): DiaryPage =
    DiaryPage(
        id = id,
        diaryId = diaryId,
        authorId = authorId,
        pageDate = pageDate,
        text = text,
        imageUri = imageUri,
        audioUri = audioUri,
        createdAt = createdAt,
    )

/**
 * Converte una pagina di dominio in entity Room.
 *
 * Il default `PENDING_UPLOAD` preserva il comportamento offline-first: una pagina creata
 * localmente deve essere visibile subito e caricata sul remoto in seguito.
 *
 * @receiver pagina applicativa da salvare nella cache locale
 * @param syncStatus stato operativo da salvare insieme all'entity locale
 * @return entity persistibile in Room
 * @sideEffects nessuno
 * @threadSafety pura; non legge né modifica stato condiviso
 */
fun DiaryPage.toEntity(syncStatus: SyncStatus = SyncStatus.PENDING_UPLOAD): DiaryPageEntity =
    DiaryPageEntity(
        id = id,
        diaryId = diaryId,
        authorId = authorId,
        pageDate = pageDate,
        text = text,
        imageUri = imageUri,
        audioUri = audioUri,
        createdAt = createdAt,
        syncStatus = syncStatus.name,
    )
