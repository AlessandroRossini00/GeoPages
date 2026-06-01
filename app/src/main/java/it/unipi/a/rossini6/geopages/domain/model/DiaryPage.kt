package it.unipi.a.rossini6.geopages.domain.model

data class DiaryPage(
    val id: String,
    val diaryId: String,
    val authorId: String,
    val pageDate: String,
    val text: String,
    val imageUri: String?,
    val audioUri: String?,
    val createdAt: Long,
)
