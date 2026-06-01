package it.unipi.a.rossini6.geopages.data.mapper

import it.unipi.a.rossini6.geopages.data.local.entity.DiaryPageEntity
import it.unipi.a.rossini6.geopages.domain.model.DiaryPage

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

fun DiaryPage.toEntity(): DiaryPageEntity =
    DiaryPageEntity(
        id = id,
        diaryId = diaryId,
        authorId = authorId,
        pageDate = pageDate,
        text = text,
        imageUri = imageUri,
        audioUri = audioUri,
        createdAt = createdAt,
    )
