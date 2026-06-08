package it.unipi.a.rossini6.geopages.data.mapper

import it.unipi.a.rossini6.geopages.data.local.entity.DiaryEntity
import it.unipi.a.rossini6.geopages.data.local.SyncStatus
import it.unipi.a.rossini6.geopages.domain.model.Diary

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
