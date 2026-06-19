package it.unipi.a.rossini6.geopages.data.mapper

import it.unipi.a.rossini6.geopages.data.remote.dto.CommentDto
import it.unipi.a.rossini6.geopages.data.remote.dto.DiaryDto
import it.unipi.a.rossini6.geopages.data.remote.dto.DiaryPageDto
import it.unipi.a.rossini6.geopages.data.remote.dto.FavoriteDto
import it.unipi.a.rossini6.geopages.data.remote.dto.UserProfileDto
import it.unipi.a.rossini6.geopages.domain.model.Comment
import it.unipi.a.rossini6.geopages.domain.model.Diary
import it.unipi.a.rossini6.geopages.domain.model.DiaryPage
import it.unipi.a.rossini6.geopages.domain.model.Favorite
import it.unipi.a.rossini6.geopages.domain.model.UserProfile

/**
 * Mapper tra rappresentazioni diverse dello stesso dato, cosi ogni layer resta isolato.
 */
fun UserProfileDto.toDomain(): UserProfile =
    UserProfile(
        id = id,
        username = username,
        fullName = fullName,
        birthDate = birthDate,
        avatarUri = avatarUri,
        createdAt = createdAt,
    )

fun UserProfile.toDto(): UserProfileDto =
    UserProfileDto(
        id = id,
        username = username,
        fullName = fullName,
        birthDate = birthDate,
        avatarUri = avatarUri,
        createdAt = createdAt,
    )

fun DiaryDto.toDomain(): Diary =
    Diary(
        id = id,
        createdBy = createdBy,
        coverImageUri = coverImageUri,
        latitude = latitude,
        longitude = longitude,
        address = address,
        createdAt = createdAt,
    )

fun Diary.toDto(): DiaryDto =
    DiaryDto(
        id = id,
        createdBy = createdBy,
        coverImageUri = coverImageUri,
        latitude = latitude,
        longitude = longitude,
        address = address,
        createdAt = createdAt,
    )

fun DiaryPageDto.toDomain(): DiaryPage =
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

fun DiaryPage.toDto(): DiaryPageDto =
    DiaryPageDto(
        id = id,
        diaryId = diaryId,
        authorId = authorId,
        pageDate = pageDate,
        text = text,
        imageUri = imageUri,
        audioUri = audioUri,
        createdAt = createdAt,
    )

fun CommentDto.toDomain(): Comment =
    Comment(
        id = id,
        pageId = pageId,
        authorId = authorId,
        text = text,
        createdAt = createdAt,
    )

fun Comment.toDto(): CommentDto =
    CommentDto(
        id = id,
        pageId = pageId,
        authorId = authorId,
        text = text,
        createdAt = createdAt,
    )

fun FavoriteDto.toDomain(): Favorite =
    Favorite(
        id = id,
        userId = userId,
        pageId = pageId,
        createdAt = createdAt,
    )

fun Favorite.toDto(): FavoriteDto =
    FavoriteDto(
        id = id,
        userId = userId,
        pageId = pageId,
        createdAt = createdAt,
    )
