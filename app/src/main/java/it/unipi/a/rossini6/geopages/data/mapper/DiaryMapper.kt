package it.unipi.a.rossini6.geopages.data.mapper

import it.unipi.a.rossini6.geopages.data.local.entity.DiaryEntity
import it.unipi.a.rossini6.geopages.data.local.SyncStatus
import it.unipi.a.rossini6.geopages.domain.model.Diary

/**
 * Converte un diario Room nel modello di dominio.
 *
 * `syncStatus` resta nel layer data perché descrive lo stato della sincronizzazione, non il
 * diario come concetto applicativo. Questa separazione impedisce a use case e UI di
 * dipendere dalla strategia offline-first del repository.
 *
 * @receiver entity letta dalla cache locale Room
 * @return diario applicativo pronto per use case e UI
 * @sideEffects nessuno
 * @threadSafety pura; non legge né modifica stato condiviso
 */
fun DiaryEntity.toDomain(): Diary =
    Diary(
        id = id,
        createdBy = createdBy,
        coverImageUri = coverImageUri,
        latitude = latitude,
        longitude = longitude,
        address = address,
        createdAt = createdAt,
    )

/**
 * Converte un diario di dominio in entity Room.
 *
 * Il default `PENDING_UPLOAD` riflette il caso più comune quando il dominio crea un nuovo
 * diario offline: il dato deve comparire subito in locale e diventare sincronizzabile in
 * seguito. I repository passano `SYNCED` quando il diario arriva già confermato dal remoto.
 *
 * @receiver diario applicativo da salvare nella cache locale
 * @param syncStatus stato operativo da salvare insieme all'entity locale
 * @return entity persistibile in Room
 * @sideEffects nessuno
 * @threadSafety pura; non legge né modifica stato condiviso
 */
fun Diary.toEntity(syncStatus: SyncStatus = SyncStatus.PENDING_UPLOAD): DiaryEntity =
    DiaryEntity(
        id = id,
        createdBy = createdBy,
        coverImageUri = coverImageUri,
        latitude = latitude,
        longitude = longitude,
        address = address,
        createdAt = createdAt,
        syncStatus = syncStatus.name,
    )
